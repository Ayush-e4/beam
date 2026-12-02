//! What this device tells devices it is trusted by: its name and its discovery key. Shared by
//! the engine (pairing, refreshing) and its listeners (answering a trusted device's hello).

use std::sync::atomic::{AtomicU32, Ordering};
use std::sync::{Mutex, PoisonError};

use beam_core::{DiscoveryKey, Hello, StaticKeypair};

#[derive(Debug, Default)]
pub(crate) struct Introduction {
    generation: AtomicU32,
    name: Mutex<String>,
}

impl Introduction {
    pub(crate) fn set_generation(&self, generation: u32) {
        self.generation.store(generation, Ordering::Relaxed);
    }

    pub(crate) fn set_name(&self, name: String) {
        *self.name.lock().unwrap_or_else(PoisonError::into_inner) = name;
    }

    /// The key this device's beacons are made with, for the current generation.
    pub(crate) fn discovery_key(&self, keypair: &StaticKeypair) -> DiscoveryKey {
        DiscoveryKey::derive(keypair, self.generation.load(Ordering::Relaxed))
    }

    /// This device's hello: its name and current discovery key.
    pub(crate) fn hello(&self, keypair: &StaticKeypair) -> Hello {
        let name = self.name.lock().unwrap_or_else(PoisonError::into_inner);
        Hello::new(&name, self.discovery_key(keypair))
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_new_generation_gives_a_new_key_and_the_hello_carries_it() {
        let keypair = StaticKeypair::generate().unwrap();
        let introduction = Introduction::default();
        introduction.set_name("Pixel 9".into());
        let first = introduction.discovery_key(&keypair);
        introduction.set_generation(1);
        let hello = introduction.hello(&keypair);
        assert_ne!(hello.discovery_key, first);
        assert_eq!(hello.discovery_key, DiscoveryKey::derive(&keypair, 1));
        assert_eq!(hello.name, "Pixel 9");
    }
}
