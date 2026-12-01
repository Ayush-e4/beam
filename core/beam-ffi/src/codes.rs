//! What a scanned pairing code is for, and a code as a QR code to show. The engine encodes QR
//! codes so the app needs no QR library of its own (as `beam-web` does for the web app).

use beam_core::PairingInvite;
use qrcode::{Color, EcLevel, QrCode};

use crate::BeamError;

/// What the device showing a pairing code is.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum PairingCodeKind {
    /// A browser: pair through the signaling service ([`crate::Engine::pair_with_browser`]).
    Browser,
    /// A device on the local network, such as a phone ([`crate::Engine::pair_with`]).
    Device,
}

/// What the device showing `code` is: a browser's code says nowhere to connect (it can't
/// accept connections), a device's lists where it listens.
///
/// # Errors
///
/// [`BeamError::Protocol`] if `code` isn't a Beam pairing code (the message says why).
#[uniffi::export]
pub fn pairing_code_kind(code: &str) -> Result<PairingCodeKind, BeamError> {
    let invite = PairingInvite::decode(code)?;
    Ok(if invite.hints.is_empty() {
        PairingCodeKind::Browser
    } else {
        PairingCodeKind::Device
    })
}

/// A QR code as a square of modules, row by row from the top left: 1 is dark, 0 is light. It
/// has no quiet zone; leave a light margin around it.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct QrModules {
    /// Modules per side.
    pub size: u32,
    /// `size × size` modules.
    pub modules: Vec<u8>,
}

/// `text` as a QR code, with medium error correction: phone cameras read it off a screen at an
/// angle or with glare.
///
/// # Errors
///
/// [`BeamError::Protocol`] if `text` doesn't fit in a QR code (a pairing code always does).
#[uniffi::export]
pub fn qr_code(text: &str) -> Result<QrModules, BeamError> {
    let too_long = || BeamError::Protocol {
        detail: "the text doesn't fit in a QR code".into(),
    };
    let code =
        QrCode::with_error_correction_level(text.as_bytes(), EcLevel::M).map_err(|_| too_long())?;
    let size = u32::try_from(code.width()).map_err(|_| too_long())?;
    let modules = code
        .to_colors()
        .into_iter()
        .map(|color| u8::from(color == Color::Dark))
        .collect();
    Ok(QrModules { size, modules })
}

#[cfg(test)]
#[path = "codes_tests.rs"]
mod tests;
