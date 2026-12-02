use beam_core::manifest::MIN_CHUNK_SIZE;
use beam_core::{ManifestItem, SafePath, TransferId};

use super::*;

fn manifest() -> Manifest {
    let item = ManifestItem {
        item_id: 1,
        path: SafePath::parse("trip/a.jpg").expect("a valid path"),
        size: 12,
        chunk_size: MIN_CHUNK_SIZE,
        modified_at_ms: None,
        mime: "image/jpeg".into(),
    };
    Manifest::new(TransferId([7; 16]), vec![item], 12).expect("a valid manifest")
}

#[test]
fn a_kept_transfer_unpacks_to_the_same_manifest_and_sender() {
    let sender = [3_u8; 32];
    let kept = pack(&manifest(), &sender).expect("packs");
    let (back, from) = unpack(&kept).expect("unpacks");
    assert_eq!(back, manifest());
    assert_eq!(from, sender);
}

#[test]
fn anything_else_is_refused() {
    let kept = pack(&manifest(), &[3; 32]).expect("packs");
    for bad in [&[][..], &[2, 0][..], &[1, 40, 1, 2][..], &kept[..10]] {
        assert!(unpack(bad).is_err(), "{bad:?}");
    }
}
