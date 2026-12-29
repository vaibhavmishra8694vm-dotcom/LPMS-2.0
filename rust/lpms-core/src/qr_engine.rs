//! Zero-dependency GF(256) Reed-Solomon encoder and QR Code (Version 1-4, Byte mode, ECC-M)
//! matrix + SVG generator written in pure Rust.

/// GF(256) multiplication with QR primitive polynomial x^8 + x^4 + x^3 + x^2 + 1 (0x11D).
pub fn gf_mul(mut a: u8, mut b: u8) -> u8 {
    let mut p = 0u8;
    for _ in 0..8 {
        if (b & 1) != 0 {
            p ^= a;
        }
        let hi = a & 0x80;
        a <<= 1;
        if hi != 0 {
            a ^= 0x1D;
        }
        b >>= 1;
    }
    p
}

fn gf_pow(exp: usize) -> u8 {
    let mut x = 1u8;
    for _ in 0..(exp % 255) {
        x = gf_mul(x, 2);
    }
    x
}

fn rs_generator_poly(deg: usize) -> Vec<u8> {
    let mut g = vec![1u8];
    for i in 0..deg {
        let root = gf_pow(i);
        let mut next = vec![0u8; g.len() + 1];
        for (j, &coef) in g.iter().enumerate() {
            next[j] ^= coef;
            next[j + 1] ^= gf_mul(coef, root);
        }
        g = next;
    }
    g
}

/// Compute `ec_count` Reed-Solomon error-correction codewords for `data`.
pub fn rs_compute_ecc(data: &[u8], ec_count: usize) -> Vec<u8> {
    let gen = rs_generator_poly(ec_count);
    let mut rem = vec![0u8; ec_count];
    for &b in data {
        let factor = b ^ rem[0];
        rem.remove(0);
        rem.push(0);
        if factor != 0 {
            for i in 0..ec_count {
                rem[i] ^= gf_mul(gen[i + 1], factor);
            }
        }
    }
    rem
}

/// Pick smallest QR version (1..=6, ECC-L) that fits `byte_len` bytes in byte mode.
/// (data_codewords, ec_codewords, size)
fn version_spec(byte_len: usize) -> Option<(u8, usize, usize, usize)> {
    let specs: &[(u8, usize, usize, usize)] = &[
        (1, 19, 7, 21),
        (2, 34, 10, 25),
        (3, 55, 15, 29),
        (4, 80, 20, 33),
        (5, 108, 26, 37),
        (6, 136, 36, 41),
    ];
    for &(ver, data_cw, ec_cw, size) in specs {
        // 4 mode bits + 8 count bits + 8*byte_len bits <= data_cw * 8
        if byte_len + 2 <= data_cw {
            return Some((ver, data_cw, ec_cw, size));
        }
    }
    None
}

fn push_bits(bits: &mut Vec<u8>, value: usize, count: usize) {
    for i in (0..count).rev() {
        bits.push(((value >> i) & 1) as u8);
    }
}

fn encode_byte_mode(payload: &[u8], data_cw: usize, ec_cw: usize) -> Vec<u8> {
    let mut bits = Vec::with_capacity((data_cw + ec_cw) * 8);
    // Mode indicator: Byte = 0100
    push_bits(&mut bits, 0b0100, 4);
    push_bits(&mut bits, payload.len(), 8);
    for &b in payload {
        push_bits(&mut bits, b as usize, 8);
    }
    // Terminator (up to 4 zeros)
    let max_bits = data_cw * 8;
    let term = (max_bits - bits.len()).min(4);
    push_bits(&mut bits, 0, term);
    while bits.len() % 8 != 0 {
        bits.push(0);
    }
    let mut codewords = Vec::with_capacity(data_cw + ec_cw);
    for chunk in bits.chunks(8) {
        let mut val = 0u8;
        for &bit in chunk {
            val = (val << 1) | bit;
        }
        codewords.push(val);
    }
    let pads = [0xECu8, 0x11u8];
    let mut pi = 0usize;
    while codewords.len() < data_cw {
        codewords.push(pads[pi % 2]);
        pi += 1;
    }
    let ecc = rs_compute_ecc(&codewords, ec_cw);
    codewords.extend_from_slice(&ecc);
    codewords
}

fn set_finder(modules: &mut [Vec<i8>], top: usize, left: usize) {
    for r in 0..7 {
        for c in 0..7 {
            let border = r == 0 || r == 6 || c == 0 || c == 6;
            let inner = (2..=4).contains(&r) && (2..=4).contains(&c);
            modules[top + r][left + c] = if border || inner { 1 } else { 0 };
        }
    }
}

fn set_alignment(modules: &mut [Vec<i8>], cr: usize, cc: usize) {
    for dr in -2i32..=2 {
        for dc in -2i32..=2 {
            let r = (cr as i32 + dr) as usize;
            let c = (cc as i32 + dc) as usize;
            let dark = dr.abs() == 2 || dc.abs() == 2 || (dr == 0 && dc == 0);
            modules[r][c] = if dark { 1 } else { 0 };
        }
    }
}

/// Build an SVG representation of a QR code (ECC-L, Mask 0, Versions 1-6).
/// Returns `None` if payload exceeds Version 6 byte capacity (134 bytes).
pub fn encode_qr_svg(payload: &str) -> Option<String> {
    let bytes = payload.as_bytes();
    let (ver, data_cw, ec_cw, size) = version_spec(bytes.len())?;
    let mut grid = vec![vec![-1i8; size]; size];

    // Finder patterns + separators
    set_finder(&mut grid, 0, 0);
    set_finder(&mut grid, 0, size - 7);
    set_finder(&mut grid, size - 7, 0);
    for i in 0..8 {
        if i < size {
            grid[7][i] = 0;
            grid[i][7] = 0;
            grid[7][size - 1 - i] = 0;
            grid[i][size - 8] = 0;
            grid[size - 8][i] = 0;
            grid[size - 1 - i][7] = 0;
        }
    }

    // Alignment pattern for versions 2..=6
    if ver >= 2 {
        let pos = size - 7;
        set_alignment(&mut grid, pos, pos);
    }

    // Timing patterns
    for i in 8..(size - 8) {
        let v = if i % 2 == 0 { 1 } else { 0 };
        if grid[6][i] == -1 {
            grid[6][i] = v;
        }
        if grid[i][6] == -1 {
            grid[i][6] = v;
        }
    }

    // Reserve dark module + format info areas
    grid[size - 8][8] = 1;
    for i in 0..9 {
        if grid[8][i] == -1 {
            grid[8][i] = 0;
        }
        if grid[i][8] == -1 {
            grid[i][8] = 0;
        }
    }
    for i in 0..8 {
        if grid[8][size - 1 - i] == -1 {
            grid[8][size - 1 - i] = 0;
        }
        if grid[size - 1 - i][8] == -1 {
            grid[size - 1 - i][8] = 0;
        }
    }

    // Place data bits in zig-zag order applying mask 0: (r + c) % 2 == 0
    let codewords = encode_byte_mode(bytes, data_cw, ec_cw);
    let mut bit_idx = 0usize;
    let total_bits = codewords.len() * 8;
    let mut right = size as i32 - 1;
    let mut upward = true;
    while right > 0 {
        if right == 6 {
            right -= 1;
        }
        for step in 0..size {
            let r = if upward { size - 1 - step } else { step };
            for dx in 0..2 {
                let c = (right - dx) as usize;
                if grid[r][c] == -1 {
                    let raw_bit = if bit_idx < total_bits {
                        ((codewords[bit_idx / 8] >> (7 - (bit_idx % 8))) & 1) as i8
                    } else {
                        0
                    };
                    bit_idx += 1;
                    let mask = if (r + c) % 2 == 0 { 1 } else { 0 };
                    grid[r][c] = raw_bit ^ mask;
                }
            }
        }
        upward = !upward;
        right -= 2;
    }

    // Format info for ECC-L (01) + Mask 0 (000) -> BCH + mask = 0x77C4 (111011111000100)
    let fmt = 0x77C4u16;
    for i in 0..15 {
        let bit = ((fmt >> (14 - i)) & 1) as i8;
        match i {
            0..=5 => grid[8][i] = bit,
            6 => grid[8][7] = bit,
            7 => grid[8][8] = bit,
            8 => grid[7][8] = bit,
            9..=14 => grid[14 - i][8] = bit,
            _ => {}
        }
        match i {
            0..=6 => grid[size - 1 - i][8] = bit,
            7..=14 => grid[8][size - 15 + i] = bit,
            _ => {}
        }
    }

    let quiet = 4usize;
    let total = size + quiet * 2;
    let mut svg = format!(
        "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 {total} {total}\" shape-rendering=\"crispEdges\"><rect width=\"{total}\" height=\"{total}\" fill=\"#fff\"/><path fill=\"#000\" d=\""
    );
    for (r, row) in grid.iter().enumerate() {
        for (c, &cell) in row.iter().enumerate() {
            if cell == 1 {
                svg.push_str(&format!("M{} {}h1v1h-1z", c + quiet, r + quiet));
            }
        }
    }
    svg.push_str("\"/></svg>");
    Some(svg)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn reed_solomon_produces_expected_length_and_svg() {
        let ecc = rs_compute_ecc(b"LPMS 2.0", 10);
        assert_eq!(ecc.len(), 10);
        let svg = encode_qr_svg("BEGIN:VCARD\nVERSION:3.0\nFN:Adv. Mishra\nEND:VCARD").unwrap();
        assert!(svg.starts_with("<svg"));
        assert!(svg.contains("h1v1h-1z"));
        assert!(svg.ends_with("</svg>"));
    }

    #[test]
    fn gf256_identity() {
        assert_eq!(gf_mul(0x57, 0x01), 0x57);
        assert_eq!(gf_mul(0x00, 0xFF), 0x00);
    }
}
