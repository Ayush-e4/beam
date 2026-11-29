//! The pairing code as a QR code. The engine encodes it so the web app needs no QR library of
//! its own; the page draws the modules (see `web/src/screens/pair/qr.ts`).

use qrcode::{Color, EcLevel, QrCode};
use wasm_bindgen::prelude::*;

use crate::Invite;
use crate::errors::invalid;

/// A QR code as a square of modules, row by row from the top left: 1 is dark, 0 is light. It
/// has no quiet zone; the page leaves a light margin around it.
#[wasm_bindgen(getter_with_clone)]
pub struct QrModules {
    /// Modules per side.
    pub size: u32,
    /// `size × size` modules.
    pub modules: Vec<u8>,
}

#[wasm_bindgen]
impl Invite {
    /// The text of [`Invite::text`] as a QR code, with medium error correction: phone cameras
    /// read it off a screen at an angle or with glare.
    ///
    /// # Errors
    ///
    /// `invalid` if the text doesn't fit in a QR code, which a pairing invite always does.
    pub fn qr(&self) -> Result<QrModules, JsValue> {
        encode(&self.text()).ok_or_else(|| invalid("the pairing code doesn't fit in a QR code"))
    }
}

fn encode(text: &str) -> Option<QrModules> {
    let code = QrCode::with_error_correction_level(text.as_bytes(), EcLevel::M).ok()?;
    let size = u32::try_from(code.width()).ok()?;
    let modules = code
        .to_colors()
        .into_iter()
        .map(|color| u8::from(color == Color::Dark))
        .collect();
    Some(QrModules { size, modules })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_code_is_a_full_square_of_modules() {
        let qr = encode("beam:example-invite-text").expect("short text fits");
        let size = usize::try_from(qr.size).expect("small");

        assert!(size >= 21, "the smallest QR code is 21 × 21");
        assert_eq!(qr.modules.len(), size * size);
        assert!(qr.modules.iter().all(|&module| module <= 1));
    }

    #[test]
    fn it_has_the_finder_squares_in_three_corners() {
        let qr = encode("beam:example-invite-text").expect("short text fits");
        let size = usize::try_from(qr.size).expect("small");
        let dark = |x: usize, y: usize| qr.modules[y * size + x] == 1;

        // Each finder square has a dark outer ring and a light ring inside it.
        for (left, top) in [(0, 0), (size - 7, 0), (0, size - 7)] {
            assert!(dark(left, top) && dark(left + 6, top + 6));
            assert!(!dark(left + 1, top + 1) && dark(left + 3, top + 3));
        }
    }

    #[test]
    fn a_real_invite_fits() {
        let identity = beam_core::StaticKeypair::generate().expect("random keys");
        let invite = beam_core::PairingInvite::new(
            identity.public(),
            beam_core::Cipher::ChaChaPoly,
            Vec::new(),
        )
        .expect("an invite");

        assert!(encode(&invite.encode()).is_some());
    }
}
