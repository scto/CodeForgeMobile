// CodeForge: Ersatz für Android (kein pidfd_open in rustix). Prüft /proc/<pid> in kurzen Abständen; die PID-Wiederverwendung
// ist hier nicht abgesichert, für den Zweck (Sprachserver beenden, wenn der Client endet) genügt das.
use std::io::{Error, ErrorKind, Result};
use std::path::PathBuf;
use std::thread::sleep;
use std::time::{Duration, Instant};

#[derive(Debug)]
pub struct WaitHandle(PathBuf);

const STEP: Duration = Duration::from_millis(250);

pub fn open(pid: i32) -> Result<WaitHandle> {
    if pid <= 0 {
        return Err(Error::new(ErrorKind::InvalidInput, format!("invalid PID {pid}")));
    }
    let path = PathBuf::from(format!("/proc/{pid}"));
    if !path.exists() {
        return Err(Error::from_raw_os_error(3)); // ESRCH
    }
    Ok(WaitHandle(path))
}

pub fn wait(handle: &mut WaitHandle, timeout: Option<Duration>) -> Result<Option<()>> {
    let start = Instant::now();
    loop {
        if !handle.0.exists() {
            return Ok(Some(()));
        }
        if let Some(t) = timeout {
            if start.elapsed() >= t {
                return Ok(None);
            }
        }
        sleep(STEP);
    }
}
