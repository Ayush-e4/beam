//! A laptop and a phone engine on loopback, shared by the transfer tests.

// Each test file uses its own part of this.
#![allow(dead_code)]

use std::fs;
use std::path::Path;
use std::sync::{Arc, Mutex};

use beam_ffi::{
    BeamError, DeviceIdentity, Engine, IncomingOffer, Listener, ProgressListener, SendResult,
    SessionCipher, TrustedKeys,
};
use tempfile::TempDir;
use tokio::sync::Notify;

pub const MIB: usize = 1024 * 1024;
pub const CIPHER: SessionCipher = SessionCipher::ChaChaPoly;

/// Trusts exactly one key.
pub struct Trusts(Vec<u8>);

impl TrustedKeys for Trusts {
    fn is_trusted(&self, public_key: Vec<u8>) -> bool {
        public_key == self.0
    }

    fn refresh_device(&self, _: Vec<u8>, _: String, _: Vec<u8>) -> bool {
        false
    }
}

/// Records every report; wakes `passed` once `threshold` bytes are done.
#[derive(Default)]
pub struct Recorder {
    pub reports: Mutex<Vec<(u64, u64)>>,
    pub threshold: u64,
    pub passed: Notify,
}

impl ProgressListener for Recorder {
    fn on_progress(&self, bytes_done: u64, bytes_total: u64) {
        self.reports.lock().unwrap().push((bytes_done, bytes_total));
        if self.threshold > 0 && bytes_done >= self.threshold {
            self.passed.notify_one();
        }
    }
}

impl Recorder {
    pub fn watching(threshold: u64) -> Arc<Self> {
        Arc::new(Self {
            threshold,
            ..Self::default()
        })
    }

    pub fn first(&self) -> (u64, u64) {
        *self.reports.lock().unwrap().first().unwrap()
    }

    pub fn last(&self) -> (u64, u64) {
        *self.reports.lock().unwrap().last().unwrap()
    }
}

pub struct Device {
    pub identity: Arc<DeviceIdentity>,
    pub engine: Arc<Engine>,
}

pub fn device() -> Device {
    let identity = DeviceIdentity::generate().unwrap();
    Device {
        engine: Engine::new(identity.clone()).unwrap(),
        identity,
    }
}

pub struct Setup {
    _dir: TempDir,
    pub source: std::path::PathBuf,
    pub inbox: std::path::PathBuf,
    pub laptop: Device,
    pub phone: Device,
    pub listener: Arc<Listener>,
}

/// A laptop that will send `album` and a phone listening on a free port.
pub async fn setup(big_file: usize) -> Setup {
    let dir = TempDir::new().unwrap();
    let source = dir.path().join("album");
    let inbox = dir.path().join("inbox");
    fs::create_dir_all(source.join("small")).unwrap();
    fs::create_dir_all(&inbox).unwrap();
    fs::write(source.join("video.bin"), noise(big_file)).unwrap();
    for n in 0..50 {
        fs::write(source.join(format!("small/{n}.txt")), format!("note {n}")).unwrap();
    }
    let (phone, laptop) = (device(), device());
    let trusted = Arc::new(Trusts(laptop.identity.public_key()));
    let listener = phone.engine.listen(0, CIPHER, trusted).await.unwrap();
    Setup {
        _dir: dir,
        source,
        inbox,
        laptop,
        phone,
        listener,
    }
}

impl Setup {
    pub async fn send(
        &self,
        outgoing: &beam_ffi::OutgoingTransfer,
        progress: Arc<Recorder>,
    ) -> Result<SendResult, BeamError> {
        let port = self.listener.port();
        let key = self.phone.identity.public_key();
        outgoing
            .send_to("127.0.0.1".into(), port, key, CIPHER, progress, None)
            .await
    }

    pub async fn accept(&self, offer: &IncomingOffer, progress: Arc<Recorder>) -> Vec<String> {
        let inbox = self.inbox.to_string_lossy().into_owned();
        offer.accept(inbox, Vec::new(), progress).await.unwrap()
    }
}

/// Incompressible bytes (xorshift). Compressible data would shrink on the wire, and the
/// receiver checkpoints by wire bytes, so the resume test couldn't count on a checkpoint.
pub fn noise(len: usize) -> Vec<u8> {
    let mut state = 0x9E37_79B9_7F4A_7C15_u64;
    (0..len)
        .map(|_| {
            state ^= state << 13;
            state ^= state >> 7;
            state ^= state << 17;
            state.to_le_bytes()[0]
        })
        .collect()
}

pub fn assert_same(source: &Path, received: &Path) {
    for entry in fs::read_dir(source).unwrap() {
        let entry = entry.unwrap();
        let there = received.join(entry.file_name());
        if entry.file_type().unwrap().is_dir() {
            assert_same(&entry.path(), &there);
        } else {
            assert!(fs::read(entry.path()).unwrap() == fs::read(&there).unwrap());
        }
    }
}
