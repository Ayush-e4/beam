//! After removing a trusted device, a phone moves to a new discovery key and tells the devices
//! it kept: they learn the new key (and its name) and answer with their own; devices that
//! don't trust it learn nothing.

// Test code reports a broken setup by panicking.
#![allow(clippy::unwrap_used, clippy::panic)]

use std::sync::{Arc, Mutex};

use beam_ffi::{
    BeamError, DeviceIdentity, Engine, Listener, PeerIntroduction, SessionCipher, TrustedKeys,
    recognise_beacon,
};

const CIPHER: SessionCipher = SessionCipher::AesGcm;

/// Trusts one key and records what it says about itself.
struct Remembers {
    friend: Vec<u8>,
    heard: Mutex<Vec<(String, Vec<u8>)>>,
}

impl TrustedKeys for Remembers {
    fn is_trusted(&self, public_key: Vec<u8>) -> bool {
        public_key == self.friend
    }

    fn refresh_device(&self, public_key: Vec<u8>, name: String, discovery_key: Vec<u8>) -> bool {
        if public_key != self.friend {
            return false;
        }
        self.heard.lock().unwrap().push((name, discovery_key));
        true
    }
}

struct Device {
    identity: Arc<DeviceIdentity>,
    engine: Arc<Engine>,
}

fn device(name: &str) -> Device {
    let identity = DeviceIdentity::generate().unwrap();
    let engine = Engine::new(identity.clone()).unwrap();
    engine.set_device_name(name.into());
    Device { identity, engine }
}

/// `device` listening on loopback, trusting `friend`.
async fn listening(device: &Device, friend: &Device) -> (Arc<Listener>, Arc<Remembers>) {
    let trust = Arc::new(Remembers {
        friend: friend.identity.public_key(),
        heard: Mutex::default(),
    });
    let listener = device
        .engine
        .listen(0, CIPHER, trust.clone())
        .await
        .unwrap();
    (listener, trust)
}

async fn refresh(from: &Device, to: &Device, port: u16) -> Result<PeerIntroduction, BeamError> {
    let key = to.identity.public_key();
    from.engine
        .refresh_peer("127.0.0.1".into(), port, key, CIPHER, None)
        .await
}

#[tokio::test(flavor = "multi_thread")]
async fn kept_devices_learn_the_new_key_and_answer_with_theirs() {
    let (phone, kept) = (device("Galaxy S21 FE"), device("Pixel 9"));
    let (listener, trust) = listening(&kept, &phone).await;

    let before = refresh(&phone, &kept, listener.port()).await.unwrap();
    phone.engine.set_discovery_generation(1);
    phone.engine.set_device_name("Ayush's S21".into());
    let after = refresh(&phone, &kept, listener.port()).await.unwrap();

    // The kept device answered with its own, unchanged, name and key.
    assert_eq!(after, before);
    assert_eq!(after.name, "Pixel 9");
    let kept_beacon = kept.engine.new_beacon().unwrap();
    assert_eq!(
        recognise_beacon(&kept_beacon, vec![after.discovery_key]),
        Some(0)
    );

    // It heard the phone's new name and key, which only the new beacons match.
    let heard = trust.heard.lock().unwrap().clone();
    let [(_, old_key), (name, new_key)] = heard.as_slice() else {
        panic!("expected two refreshes, heard {heard:?}");
    };
    assert_eq!(name, "Ayush's S21");
    let beacon = phone.engine.new_beacon().unwrap();
    assert_eq!(recognise_beacon(&beacon, vec![new_key.clone()]), Some(0));
    assert_eq!(recognise_beacon(&beacon, vec![old_key.clone()]), None);
}

#[tokio::test(flavor = "multi_thread")]
async fn a_device_that_does_not_trust_the_phone_tells_and_keeps_nothing() {
    let (phone, stranger, someone) = (device("Phone"), device("Stranger"), device("Someone"));
    let (listener, trust) = listening(&stranger, &someone).await;

    let error = refresh(&phone, &stranger, listener.port())
        .await
        .unwrap_err();

    assert!(matches!(error, BeamError::Protocol { .. }), "{error:?}");
    assert!(trust.heard.lock().unwrap().is_empty());
}
