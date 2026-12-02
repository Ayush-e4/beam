//! The app's answer to "is this a trusted device?", asked for every incoming offer, and the
//! place a trusted device's new name and discovery key are kept.

/// The app's trusted devices, as the engine sees them. Called on an engine thread for each
/// incoming offer; keep it quick (an in-memory lookup).
#[uniffi::export(with_foreign)]
pub trait TrustedKeys: Send + Sync {
    /// Whether the device with this public key is one this device paired with.
    fn is_trusted(&self, public_key: Vec<u8>) -> bool;

    /// A trusted device reconnected to say its current `name` and `discovery_key` (it moved
    /// to a new discovery generation, or was renamed): keep them with it. Returns whether the
    /// device is trusted; for any other device keep nothing and return false.
    fn refresh_device(&self, public_key: Vec<u8>, name: String, discovery_key: Vec<u8>) -> bool;
}
