uniffi::setup_scaffolding!();

use std::collections::{HashSet, VecDeque};
use std::fs::{self, File};
use std::io;
use std::path::{Path, PathBuf};
use std::sync::{Arc, Mutex};
use std::time::{SystemTime, UNIX_EPOCH};
use zip::ZipArchive;

#[derive(Debug, Clone, uniffi::Record)]
pub struct FileItem {
    pub name: String,
    pub ext: String,
    pub is_dir: bool,
    pub size: u64,
    pub modified_ms: i64,
    pub created_ms: i64,
    pub is_hidden: bool,
    pub is_readonly: bool,
    pub is_symlink: bool,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct ArchiveItem {
    pub path: String,
    pub size: u64,
    pub packed: u64,
    pub is_dir: bool,
    pub modified_ms: i64,
    pub encrypted: bool,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct SearchOptions {
    pub root: String,
    pub query: String,
    pub max_results: u32,
    pub max_depth: u32,
    pub include_hidden: bool,
    pub case_sensitive: bool,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct SearchHit {
    pub path: String,
    pub name: String,
    pub is_dir: bool,
    pub size: u64,
    pub modified_ms: i64,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct RenameInput {
    pub name: String,
    pub is_dir: bool,
    pub modified_ms: i64,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct RenameOutcome {
    pub name: String,
    pub error: Option<String>,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct RenameStep {
    pub from: String,
    pub to: String,
}

#[derive(Debug, Clone, Copy, uniffi::Enum)]
pub enum SortColumn {
    Name,
    Modified,
    Created,
    Size,
}

#[derive(Debug, Clone, Copy, uniffi::Enum)]
pub enum SortOrder {
    Asc,
    Desc,
}

#[derive(Debug, Clone, uniffi::Enum)]
pub enum RenameMode {
    FindReplace {
        find: String,
        replace: String,
        case_insensitive: bool,
        regex: bool,
    },
    Pattern {
        pattern: String,
        start: i64,
        step: i64,
    },
    Case {
        kind: u8,
    },
    PrefixSuffix {
        prefix: String,
        suffix: String,
    },
}

#[derive(Debug, thiserror::Error, uniffi::Error)]
pub enum ListingError {
    #[error("Folder not found: {path}")]
    NotFound { path: String },
    #[error("Permission denied: {path}")]
    PermissionDenied { path: String },
    #[error("I/O error on {path}: {detail}")]
    Io { path: String, detail: String },
}

#[derive(Debug, thiserror::Error, uniffi::Error)]
pub enum ArchiveError {
    #[error("Archive error: {detail}")]
    Failed { detail: String },
}

fn system_time_to_ms(t: Option<SystemTime>) -> i64 {
    t.and_then(|st| st.duration_since(UNIX_EPOCH).ok())
        .map(|d| d.as_millis() as i64)
        .unwrap_or(0)
}

fn read_dir_items(dir: &Path) -> Result<Vec<FileItem>, ListingError> {
    if !dir.exists() {
        return Err(ListingError::NotFound {
            path: dir.to_string_lossy().into_owned(),
        });
    }
    let entries = fs::read_dir(dir).map_err(|e| match e.kind() {
        io::ErrorKind::NotFound => ListingError::NotFound {
            path: dir.to_string_lossy().into_owned(),
        },
        io::ErrorKind::PermissionDenied => ListingError::PermissionDenied {
            path: dir.to_string_lossy().into_owned(),
        },
        _ => ListingError::Io {
            path: dir.to_string_lossy().into_owned(),
            detail: e.to_string(),
        },
    })?;

    let mut out = Vec::new();
    for entry in entries.flatten() {
        let path = entry.path();
        let name = entry.file_name().to_string_lossy().into_owned();
        let sym_meta = fs::symlink_metadata(&path).ok();
        let is_symlink = sym_meta
            .as_ref()
            .map(|m| m.file_type().is_symlink())
            .unwrap_or(false);
        let meta = fs::metadata(&path).ok().or(sym_meta);
        let is_dir = meta.as_ref().map(|m| m.is_dir()).unwrap_or(false);
        let size = if is_dir {
            0
        } else {
            meta.as_ref().map(|m| m.len()).unwrap_or(0)
        };
        let modified_ms = system_time_to_ms(meta.as_ref().and_then(|m| m.modified().ok()));
        let created_ms = system_time_to_ms(meta.as_ref().and_then(|m| m.created().ok()));
        let is_readonly = meta
            .as_ref()
            .map(|m| m.permissions().readonly())
            .unwrap_or(false);
        let ext = if is_dir {
            String::new()
        } else {
            path.extension()
                .map(|e| e.to_string_lossy().to_lowercase())
                .unwrap_or_default()
        };
        let is_hidden = name.starts_with('.');

        out.push(FileItem {
            name,
            ext,
            is_dir,
            size,
            modified_ms,
            created_ms,
            is_hidden,
            is_readonly,
            is_symlink,
        });
    }
    Ok(out)
}

struct FolderState {
    path: PathBuf,
    raw: Vec<FileItem>,
    view: Vec<FileItem>,
    show_hidden: bool,
    dot_hidden: bool,
    query: String,
    sort_col: SortColumn,
    sort_order: SortOrder,
    dirs_first: bool,
}

impl FolderState {
    fn rebuild_view(&mut self) {
        let q = self.query.trim().to_lowercase();
        let mut filtered: Vec<FileItem> = self
            .raw
            .iter()
            .filter(|item| {
                if !self.show_hidden && self.dot_hidden && item.is_hidden {
                    return false;
                }
                if !q.is_empty() && !item.name.to_lowercase().contains(&q) {
                    return false;
                }
                true
            })
            .cloned()
            .collect();

        let col = self.sort_col;
        let order = self.sort_order;
        let dirs_first = self.dirs_first;

        filtered.sort_by(|a, b| {
            if dirs_first && a.is_dir != b.is_dir {
                return b.is_dir.cmp(&a.is_dir);
            }
            let ord = match col {
                SortColumn::Name => a.name.to_lowercase().cmp(&b.name.to_lowercase()),
                SortColumn::Modified => a.modified_ms.cmp(&b.modified_ms),
                SortColumn::Created => a.created_ms.cmp(&b.created_ms),
                SortColumn::Size => a.size.cmp(&b.size),
            };
            match order {
                SortOrder::Asc => ord,
                SortOrder::Desc => ord.reverse(),
            }
        });
        self.view = filtered;
    }
}

#[derive(uniffi::Object)]
pub struct Folder {
    inner: Mutex<FolderState>,
}

#[uniffi::export]
impl Folder {
    #[uniffi::constructor]
    pub fn open(path: String) -> Result<Arc<Self>, ListingError> {
        let dir = PathBuf::from(&path);
        let raw = read_dir_items(&dir)?;
        let mut state = FolderState {
            path: dir,
            raw,
            view: Vec::new(),
            show_hidden: false,
            dot_hidden: true,
            query: String::new(),
            sort_col: SortColumn::Name,
            sort_order: SortOrder::Asc,
            dirs_first: true,
        };
        state.rebuild_view();
        Ok(Arc::new(Self {
            inner: Mutex::new(state),
        }))
    }

    pub fn refresh(&self) -> Result<(), ListingError> {
        let mut state = self.inner.lock().unwrap();
        let raw = read_dir_items(&state.path)?;
        state.raw = raw;
        state.rebuild_view();
        Ok(())
    }

    pub fn path(&self) -> String {
        self.inner
            .lock()
            .unwrap()
            .path
            .to_string_lossy()
            .into_owned()
    }

    pub fn len(&self) -> u32 {
        self.inner.lock().unwrap().view.len() as u32
    }

    pub fn is_empty(&self) -> bool {
        self.inner.lock().unwrap().view.is_empty()
    }

    pub fn item(&self, index: u32) -> Option<FileItem> {
        self.inner.lock().unwrap().view.get(index as usize).cloned()
    }

    pub fn items(&self, offset: u32, limit: u32) -> Vec<FileItem> {
        let state = self.inner.lock().unwrap();
        let start = (offset as usize).min(state.view.len());
        let end = start.saturating_add(limit as usize).min(state.view.len());
        state.view[start..end].to_vec()
    }

    pub fn set_filter(&self, show_hidden: bool, dot_hidden: bool, query: String) {
        let mut state = self.inner.lock().unwrap();
        state.show_hidden = show_hidden;
        state.dot_hidden = dot_hidden;
        state.query = query;
        state.rebuild_view();
    }

    pub fn sort_by(&self, column: SortColumn, order: SortOrder, dirs_first: bool) {
        let mut state = self.inner.lock().unwrap();
        state.sort_col = column;
        state.sort_order = order;
        state.dirs_first = dirs_first;
        state.rebuild_view();
    }
}

#[uniffi::export]
pub fn search_files(options: SearchOptions) -> Vec<SearchHit> {
    let raw_query = options.query.trim();
    if raw_query.is_empty() || options.max_results == 0 {
        return Vec::new();
    }
    let needle = if options.case_sensitive {
        raw_query.to_string()
    } else {
        raw_query.to_lowercase()
    };

    let root = PathBuf::from(&options.root);
    if !root.is_dir() {
        return Vec::new();
    }

    let mut results = Vec::new();
    let mut visited = HashSet::new();
    let mut queue = VecDeque::new();
    queue.push_back((root, 0u32));

    while let Some((dir, depth)) = queue.pop_front() {
        if depth > options.max_depth || results.len() >= options.max_results as usize {
            break;
        }
        let canon = fs::canonicalize(&dir).unwrap_or_else(|_| dir.clone());
        if !visited.insert(canon) {
            continue;
        }
        let Ok(entries) = fs::read_dir(&dir) else {
            continue;
        };
        for entry in entries.flatten() {
            let name = entry.file_name().to_string_lossy().into_owned();
            if !options.include_hidden && name.starts_with('.') {
                continue;
            }
            let path = entry.path();
            let meta = fs::metadata(&path).ok();
            let is_dir = meta.as_ref().map(|m| m.is_dir()).unwrap_or(false);
            let haystack = if options.case_sensitive {
                name.clone()
            } else {
                name.to_lowercase()
            };
            if haystack.contains(&needle) {
                results.push(SearchHit {
                    path: path.to_string_lossy().into_owned(),
                    name,
                    is_dir,
                    size: if is_dir {
                        0
                    } else {
                        meta.as_ref().map(|m| m.len()).unwrap_or(0)
                    },
                    modified_ms: system_time_to_ms(meta.as_ref().and_then(|m| m.modified().ok())),
                });
                if results.len() >= options.max_results as usize {
                    break;
                }
            }
            if is_dir && depth < options.max_depth {
                queue.push_back((path, depth + 1));
            }
        }
    }
    results
}

#[uniffi::export]
pub fn is_archive(path: String) -> bool {
    let ext = Path::new(&path)
        .extension()
        .map(|e| e.to_string_lossy().to_lowercase())
        .unwrap_or_default();
    matches!(ext.as_str(), "zip" | "jar")
}

#[uniffi::export]
pub fn list_archive(path: String, _password: Option<String>) -> Result<Vec<ArchiveItem>, ArchiveError> {
    let file = File::open(&path).map_err(|e| ArchiveError::Failed {
        detail: e.to_string(),
    })?;
    let mut archive = ZipArchive::new(file).map_err(|e| ArchiveError::Failed {
        detail: e.to_string(),
    })?;
    let mut out = Vec::with_capacity(archive.len().min(2000));
    for i in 0..archive.len().min(2000) {
        if let Ok(entry) = archive.by_index(i) {
            out.push(ArchiveItem {
                path: entry.name().to_string(),
                size: entry.size(),
                packed: entry.compressed_size(),
                is_dir: entry.is_dir(),
                modified_ms: 0,
                encrypted: entry.encrypted(),
            });
        }
    }
    Ok(out)
}

#[uniffi::export]
pub fn extract_archive(
    archive_path: String,
    dest_dir: String,
    _password: Option<String>,
) -> Result<u64, ArchiveError> {
    let file = File::open(&archive_path).map_err(|e| ArchiveError::Failed {
        detail: e.to_string(),
    })?;
    let mut archive = ZipArchive::new(file).map_err(|e| ArchiveError::Failed {
        detail: e.to_string(),
    })?;
    let dest_root = PathBuf::from(&dest_dir);
    fs::create_dir_all(&dest_root).map_err(|e| ArchiveError::Failed {
        detail: e.to_string(),
    })?;
    let canon_root = fs::canonicalize(&dest_root).unwrap_or_else(|_| dest_root.clone());

    let mut extracted = 0u64;
    for i in 0..archive.len() {
        let mut entry = archive.by_index(i).map_err(|e| ArchiveError::Failed {
            detail: e.to_string(),
        })?;
        // enclosed_name() prevents zip-slip path traversal attacks
        let Some(rel_path) = entry.enclosed_name().map(|p| p.to_path_buf()) else {
            continue;
        };
        let out_path = canon_root.join(rel_path);
        if !out_path.starts_with(&canon_root) {
            continue;
        }
        if entry.is_dir() {
            fs::create_dir_all(&out_path).map_err(|e| ArchiveError::Failed {
                detail: e.to_string(),
            })?;
        } else {
            if let Some(parent) = out_path.parent() {
                fs::create_dir_all(parent).map_err(|e| ArchiveError::Failed {
                    detail: e.to_string(),
                })?;
            }
            let mut outfile = File::create(&out_path).map_err(|e| ArchiveError::Failed {
                detail: e.to_string(),
            })?;
            io::copy(&mut entry, &mut outfile).map_err(|e| ArchiveError::Failed {
                detail: e.to_string(),
            })?;
            extracted += 1;
        }
    }
    Ok(extracted)
}

#[uniffi::export]
pub fn rename_preview(
    items: Vec<RenameInput>,
    mode: RenameMode,
    include_ext: bool,
    existing: Vec<String>,
) -> Vec<RenameOutcome> {
    let existing_set: HashSet<String> = existing.into_iter().map(|s| s.to_lowercase()).collect();
    items
        .into_iter()
        .enumerate()
        .map(|(idx, item)| {
            let (stem, ext) = if !include_ext && !item.is_dir {
                match item.name.rfind('.') {
                    Some(pos) if pos > 0 => (item.name[..pos].to_string(), item.name[pos..].to_string()),
                    _ => (item.name.clone(), String::new()),
                }
            } else {
                (item.name.clone(), String::new())
            };

            let new_stem = match &mode {
                RenameMode::PrefixSuffix { prefix, suffix } => {
                    format!("{prefix}{stem}{suffix}")
                }
                RenameMode::FindReplace {
                    find,
                    replace,
                    case_insensitive,
                    ..
                } => {
                    if find.is_empty() {
                        stem
                    } else if *case_insensitive {
                        let lower_stem = stem.to_lowercase();
                        let lower_find = find.to_lowercase();
                        if let Some(pos) = lower_stem.find(&lower_find) {
                            let mut out = String::new();
                            out.push_str(&stem[..pos]);
                            out.push_str(replace);
                            out.push_str(&stem[pos + find.len()..]);
                            out
                        } else {
                            stem
                        }
                    } else {
                        stem.replace(find.as_str(), replace.as_str())
                    }
                }
                RenameMode::Pattern {
                    pattern,
                    start,
                    step,
                } => {
                    let num = start + (idx as i64) * step;
                    pattern
                        .replace("{name}", &stem)
                        .replace("{n}", &num.to_string())
                }
                RenameMode::Case { kind } => match kind {
                    0 => stem.to_lowercase(),
                    1 => stem.to_uppercase(),
                    _ => stem,
                },
            };

            let final_name = format!("{new_stem}{ext}");
            let error = if final_name.is_empty() {
                Some("Empty name".to_string())
            } else if final_name != item.name && existing_set.contains(&final_name.to_lowercase()) {
                Some("Name conflict".to_string())
            } else {
                None
            };
            RenameOutcome {
                name: final_name,
                error,
            }
        })
        .collect()
}

#[uniffi::export]
pub fn rename_plan(steps: Vec<RenameStep>) -> Vec<RenameStep> {
    steps
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::io::Write;
    use zip::write::SimpleFileOptions;

    #[test]
    fn folder_list_filter_sort_and_search() {
        let dir = std::env::temp_dir().join(format!("rf_ffi_test_{}", std::process::id()));
        let _ = fs::remove_dir_all(&dir);
        fs::create_dir_all(dir.join("Sub")).unwrap();
        fs::write(dir.join("alpha.txt"), b"hello").unwrap();
        fs::write(dir.join("beta.jpg"), b"world!").unwrap();
        fs::write(dir.join(".hidden"), b"secret").unwrap();
        fs::write(dir.join("Sub").join("nested_alpha.txt"), b"deep").unwrap();

        let folder = Folder::open(dir.to_string_lossy().into_owned()).unwrap();
        assert_eq!(folder.len(), 3); // Sub, alpha.txt, beta.jpg (.hidden excluded)
        assert_eq!(folder.item(0).unwrap().name, "Sub"); // dirs first

        folder.set_filter(true, true, String::new());
        assert_eq!(folder.len(), 4);

        folder.sort_by(SortColumn::Name, SortOrder::Desc, true);
        assert_eq!(folder.item(0).unwrap().name, "Sub");
        assert_eq!(folder.item(1).unwrap().name, "beta.jpg");

        let hits = search_files(SearchOptions {
            root: dir.to_string_lossy().into_owned(),
            query: "ALPHA".to_string(),
            max_results: 50,
            max_depth: 5,
            include_hidden: false,
            case_sensitive: false,
        });
        assert_eq!(hits.len(), 2);

        let _ = fs::remove_dir_all(&dir);
    }

    #[test]
    fn zip_list_and_extract_roundtrip() {
        let base = std::env::temp_dir().join(format!("rf_zip_test_{}", std::process::id()));
        let _ = fs::remove_dir_all(&base);
        fs::create_dir_all(&base).unwrap();

        let zip_path = base.join("sample.zip");
        {
            let f = File::create(&zip_path).unwrap();
            let mut zw = zip::ZipWriter::new(f);
            zw.start_file("folder/hello.txt", SimpleFileOptions::default()).unwrap();
            zw.write_all(b"rust-engine-ok").unwrap();
            zw.finish().unwrap();
        }

        assert!(is_archive(zip_path.to_string_lossy().into_owned()));
        let items = list_archive(zip_path.to_string_lossy().into_owned(), None).unwrap();
        assert_eq!(items.len(), 1);
        assert_eq!(items[0].path, "folder/hello.txt");

        let out_dir = base.join("out");
        let count = extract_archive(
            zip_path.to_string_lossy().into_owned(),
            out_dir.to_string_lossy().into_owned(),
            None,
        )
        .unwrap();
        assert_eq!(count, 1);
        assert_eq!(
            fs::read_to_string(out_dir.join("folder/hello.txt")).unwrap(),
            "rust-engine-ok"
        );

        let _ = fs::remove_dir_all(&base);
    }

    #[test]
    fn rename_preview_prefix_suffix() {
        let out = rename_preview(
            vec![RenameInput {
                name: "photo.jpg".to_string(),
                is_dir: false,
                modified_ms: 0,
            }],
            RenameMode::PrefixSuffix {
                prefix: "AS_".to_string(),
                suffix: "_v1".to_string(),
            },
            false,
            vec![],
        );
        assert_eq!(out[0].name, "AS_photo_v1.jpg");
        assert!(out[0].error.is_none());
    }
}
