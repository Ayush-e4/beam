use std::net::{Ipv4Addr, SocketAddr};

use beam_core::{Cipher, PairingInvite, StaticKeypair};

use super::*;

fn invite(hints: Vec<SocketAddr>) -> String {
    let identity = StaticKeypair::generate().expect("random keys");
    PairingInvite::new(identity.public(), Cipher::AesGcm, hints)
        .expect("an invite")
        .encode()
}

#[test]
fn a_code_without_addresses_is_a_browsers() {
    assert_eq!(
        pairing_code_kind(&invite(Vec::new())).expect("a code"),
        PairingCodeKind::Browser
    );
}

#[test]
fn a_code_with_addresses_is_a_devices() {
    let hint = SocketAddr::from((Ipv4Addr::new(192, 168, 1, 20), 4040));
    assert_eq!(
        pairing_code_kind(&invite(vec![hint])).expect("a code"),
        PairingCodeKind::Device
    );
}

#[test]
fn other_text_is_not_a_code() {
    let error = pairing_code_kind("https://example.com").expect_err("not a code");
    assert!(matches!(error, BeamError::Protocol { .. }), "{error:?}");
}

#[test]
fn a_real_code_fits_in_a_full_square() {
    let hint = SocketAddr::from((Ipv4Addr::new(192, 168, 1, 20), 4040));
    let qr = qr_code(&invite(vec![hint; 4])).expect("fits");
    let size = usize::try_from(qr.size).expect("small");
    assert!(size >= 21, "the smallest QR code is 21 × 21");
    assert_eq!(qr.modules.len(), size * size);
    assert!(qr.modules.iter().all(|&module| module <= 1));
}

#[test]
fn it_has_the_finder_squares_in_three_corners() {
    let qr = qr_code("BEAM1:example").expect("fits");
    let size = usize::try_from(qr.size).expect("small");
    let dark = |x: usize, y: usize| qr.modules[y * size + x] == 1;
    for (left, top) in [(0, 0), (size - 7, 0), (0, size - 7)] {
        assert!(dark(left, top) && dark(left + 6, top + 6));
        assert!(!dark(left + 1, top + 1) && dark(left + 3, top + 3));
    }
}

#[test]
fn text_too_long_for_any_qr_code_is_refused() {
    let error = qr_code(&"x".repeat(8_000)).expect_err("too long");
    assert!(matches!(error, BeamError::Protocol { .. }), "{error:?}");
}
