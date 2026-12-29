//! Zero-dependency pure-Rust ZIP (STORE method) reader/writer with IEEE 802.3 CRC-32
//! and strict Zip Slip path validation for LPMS encrypted/plain backup archives.

const LOCAL_FILE_SIG: u32 = 0x0403_4b50;
const CENTRAL_DIR_SIG: u32 = 0x0201_4b50;
const END_OF_CD_SIG: u32 = 0x0605_4b50;
const MAX_ENTRY_BYTES: usize = 80 * 1024 * 1024;

/// Compute standard IEEE 802.3 CRC-32 checksum.
pub fn crc32(data: &[u8]) -> u32 {
    let mut crc: u32 = 0xFFFF_FFFF;
    for &byte in data {
        crc ^= byte as u32;
        for _ in 0..8 {
            let mask = (crc & 1).wrapping_neg();
            crc = (crc >> 1) ^ (0xEDB8_8320 & mask);
        }
    }
    !crc
}

/// Strictly validate an archive entry path to prevent Zip Slip / directory traversal.
pub fn is_safe_entry_name(name: &str) -> bool {
    if name.is_empty() || name.len() > 512 {
        return false;
    }
    if name.starts_with('/') || name.starts_with('\\') || name.contains('\0') {
        return false;
    }
    // Reject Windows drive letters like C:\
    if name.len() >= 2 && name.as_bytes()[1] == b':' {
        return false;
    }
    let normalized = name.replace('\\', "/");
    for seg in normalized.split('/') {
        if seg == ".." {
            return false;
        }
    }
    true
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ZipItem {
    pub name: String,
    pub data: Vec<u8>,
}

/// Write a slice of `(name, data)` entries into a valid ZIP archive using STORE (uncompressed).
/// Rejects unsafe entry names with `Err`.
pub fn build_zip(entries: &[ZipItem]) -> Result<Vec<u8>, &'static str> {
    let mut out = Vec::new();
    let mut central_dir = Vec::new();

    for item in entries {
        if !is_safe_entry_name(&item.name) {
            return Err("Unsafe zip entry name");
        }
        if item.data.len() > MAX_ENTRY_BYTES {
            return Err("Zip entry exceeds safety size limit");
        }
        let name_bytes = item.name.as_bytes();
        let checksum = crc32(&item.data);
        let size = item.data.len() as u32;
        let local_offset = out.len() as u32;

        // Local file header (30 bytes + name)
        out.extend_from_slice(&LOCAL_FILE_SIG.to_le_bytes());
        out.extend_from_slice(&20u16.to_le_bytes()); // version needed
        out.extend_from_slice(&0x0800u16.to_le_bytes()); // UTF-8 flag
        out.extend_from_slice(&0u16.to_le_bytes()); // method STORE
        out.extend_from_slice(&0u16.to_le_bytes()); // mod time
        out.extend_from_slice(&0u16.to_le_bytes()); // mod date
        out.extend_from_slice(&checksum.to_le_bytes());
        out.extend_from_slice(&size.to_le_bytes()); // compressed size
        out.extend_from_slice(&size.to_le_bytes()); // uncompressed size
        out.extend_from_slice(&(name_bytes.len() as u16).to_le_bytes());
        out.extend_from_slice(&0u16.to_le_bytes()); // extra len
        out.extend_from_slice(name_bytes);
        out.extend_from_slice(&item.data);

        // Central directory header (46 bytes + name)
        central_dir.extend_from_slice(&CENTRAL_DIR_SIG.to_le_bytes());
        central_dir.extend_from_slice(&20u16.to_le_bytes()); // version made by
        central_dir.extend_from_slice(&20u16.to_le_bytes()); // version needed
        central_dir.extend_from_slice(&0x0800u16.to_le_bytes()); // UTF-8 flag
        central_dir.extend_from_slice(&0u16.to_le_bytes()); // method STORE
        central_dir.extend_from_slice(&0u16.to_le_bytes()); // mod time
        central_dir.extend_from_slice(&0u16.to_le_bytes()); // mod date
        central_dir.extend_from_slice(&checksum.to_le_bytes());
        central_dir.extend_from_slice(&size.to_le_bytes());
        central_dir.extend_from_slice(&size.to_le_bytes());
        central_dir.extend_from_slice(&(name_bytes.len() as u16).to_le_bytes());
        central_dir.extend_from_slice(&0u16.to_le_bytes()); // extra len
        central_dir.extend_from_slice(&0u16.to_le_bytes()); // comment len
        central_dir.extend_from_slice(&0u16.to_le_bytes()); // disk start
        central_dir.extend_from_slice(&0u16.to_le_bytes()); // internal attr
        central_dir.extend_from_slice(&0u32.to_le_bytes()); // external attr
        central_dir.extend_from_slice(&local_offset.to_le_bytes());
        central_dir.extend_from_slice(name_bytes);
    }

    let cd_offset = out.len() as u32;
    let cd_size = central_dir.len() as u32;
    out.extend_from_slice(&central_dir);

    // End of central directory record (22 bytes)
    let count = entries.len() as u16;
    out.extend_from_slice(&END_OF_CD_SIG.to_le_bytes());
    out.extend_from_slice(&0u16.to_le_bytes()); // disk number
    out.extend_from_slice(&0u16.to_le_bytes()); // disk with CD
    out.extend_from_slice(&count.to_le_bytes());
    out.extend_from_slice(&count.to_le_bytes());
    out.extend_from_slice(&cd_size.to_le_bytes());
    out.extend_from_slice(&cd_offset.to_le_bytes());
    out.extend_from_slice(&0u16.to_le_bytes()); // comment length

    Ok(out)
}

/// Validate a ZIP archive byte stream (STORE entries) and verify every entry's path safety and CRC-32.
pub fn parse_and_verify_zip(bytes: &[u8]) -> Result<Vec<ZipItem>, &'static str> {
    let mut items = Vec::new();
    let mut pos = 0usize;

    while pos + 4 <= bytes.len() {
        let sig = u32::from_le_bytes([bytes[pos], bytes[pos + 1], bytes[pos + 2], bytes[pos + 3]]);
        if sig == CENTRAL_DIR_SIG || sig == END_OF_CD_SIG {
            break;
        }
        if sig != LOCAL_FILE_SIG {
            return Err("Invalid ZIP local header signature");
        }
        if pos + 30 > bytes.len() {
            return Err("Truncated ZIP local header");
        }
        let method = u16::from_le_bytes([bytes[pos + 8], bytes[pos + 9]]);
        if method != 0 {
            return Err("Only STORE (uncompressed) entries supported by direct Rust reader");
        }
        let expected_crc = u32::from_le_bytes([
            bytes[pos + 14],
            bytes[pos + 15],
            bytes[pos + 16],
            bytes[pos + 17],
        ]);
        let comp_size = u32::from_le_bytes([
            bytes[pos + 18],
            bytes[pos + 19],
            bytes[pos + 20],
            bytes[pos + 21],
        ]) as usize;
        let name_len = u16::from_le_bytes([bytes[pos + 26], bytes[pos + 27]]) as usize;
        let extra_len = u16::from_le_bytes([bytes[pos + 28], bytes[pos + 29]]) as usize;

        if comp_size > MAX_ENTRY_BYTES {
            return Err("ZIP entry exceeds maximum allowed size");
        }
        let header_end = pos
            .checked_add(30)
            .and_then(|v| v.checked_add(name_len))
            .and_then(|v| v.checked_add(extra_len))
            .ok_or("ZIP header length overflow")?;
        let data_end = header_end
            .checked_add(comp_size)
            .ok_or("ZIP data length overflow")?;
        if data_end > bytes.len() {
            return Err("Truncated ZIP entry payload");
        }

        let name = std::str::from_utf8(&bytes[pos + 30..pos + 30 + name_len])
            .map_err(|_| "Invalid UTF-8 entry name")?
            .to_string();
        if !is_safe_entry_name(&name) {
            return Err("Blocked unsafe path in ZIP archive");
        }
        let payload = &bytes[header_end..data_end];
        if crc32(payload) != expected_crc {
            return Err("CRC-32 mismatch in ZIP entry");
        }
        items.push(ZipItem {
            name,
            data: payload.to_vec(),
        });
        pos = data_end;
    }

    Ok(items)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn crc32_matches_standard_vector() {
        assert_eq!(crc32(b"123456789"), 0xCBF4_3926);
    }

    #[test]
    fn zip_roundtrip_and_zip_slip_guard() {
        let entries = vec![
            ZipItem {
                name: "backup.json".to_string(),
                data: br#"{"app":"LPMS","backupVersion":2}"#.to_vec(),
            },
            ZipItem {
                name: "case_documents/1/order.txt".to_string(),
                data: "आदेश संख्या 12".as_bytes().to_vec(),
            },
        ];
        let zip = build_zip(&entries).unwrap();
        let parsed = parse_and_verify_zip(&zip).unwrap();
        assert_eq!(parsed, entries);

        let evil = vec![ZipItem {
            name: "../evil.so".to_string(),
            data: b"bad".to_vec(),
        }];
        assert!(build_zip(&evil).is_err());
        assert!(!is_safe_entry_name("/etc/passwd"));
        assert!(!is_safe_entry_name("a/../../b"));
        assert!(!is_safe_entry_name("C:\\Windows\\system.ini"));
    }

    #[test]
    fn detects_corrupted_crc() {
        let mut zip = build_zip(&[ZipItem {
            name: "a.txt".to_string(),
            data: b"hello world".to_vec(),
        }])
        .unwrap();
        // Flip a payload byte
        zip[38] ^= 0xFF;
        assert!(parse_and_verify_zip(&zip).is_err());
    }
}
