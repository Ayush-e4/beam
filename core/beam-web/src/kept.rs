//! What the web app keeps of a received transfer so it can find the files in OPFS again after
//! a reload: the transfer's manifest and its sender, which name its staging folder. The files
//! themselves stay where they landed; nothing is copied.

use beam_core::offer::{decode_manifest, encode_manifest};
use beam_core::{BeamError, Manifest, Result};

const VERSION: u8 = 1;

/// Packs `manifest` and `sender` as `[version][sender length][sender][manifest]`.
pub(crate) fn pack(manifest: &Manifest, sender: &[u8]) -> Result<Vec<u8>> {
    let length = u8::try_from(sender.len())
        .map_err(|_| BeamError::Malformed("sender key is too long to keep".into()))?;
    let mut out = vec![VERSION, length];
    out.extend_from_slice(sender);
    out.extend_from_slice(&encode_manifest(manifest)?);
    Ok(out)
}

/// The manifest and sender [`pack`] packed.
pub(crate) fn unpack(kept: &[u8]) -> Result<(Manifest, Vec<u8>)> {
    let malformed = || BeamError::Malformed("not a kept transfer".into());
    let (&version, rest) = kept.split_first().ok_or_else(malformed)?;
    if version != VERSION {
        return Err(malformed());
    }
    let (&length, rest) = rest.split_first().ok_or_else(malformed)?;
    if rest.len() < usize::from(length) {
        return Err(malformed());
    }
    let (sender, manifest) = rest.split_at(usize::from(length));
    Ok((decode_manifest(manifest)?, sender.to_vec()))
}

#[cfg(test)]
#[path = "kept_tests.rs"]
mod tests;
