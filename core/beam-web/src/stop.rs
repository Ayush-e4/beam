//! A page's `AbortSignal` as the stop of a transfer (see `beam_core::transfer::stopping`):
//! when the person cancels, the engine tells the phone, rather than only cutting the stream.

use std::future::pending;

use tokio::sync::oneshot;
use wasm_bindgen::JsCast;
use wasm_bindgen::closure::Closure;
use web_sys::AbortSignal;

/// Resolves once `signal` aborts, at once if it already has; never without a signal.
pub(crate) async fn aborted(signal: Option<AbortSignal>) {
    let Some(signal) = signal else {
        return pending().await;
    };
    if signal.aborted() {
        return;
    }
    let (abort, aborts) = oneshot::channel::<()>();
    let on_abort = Closure::once(move || {
        let _ = abort.send(()); // nobody may wait any more
    });
    let listening = signal
        .add_event_listener_with_callback("abort", on_abort.as_ref().unchecked_ref())
        .is_ok();
    if !listening {
        return pending().await; // can't hear it: the page still cuts the stream
    }
    let _ = aborts.await;
    let _ = signal.remove_event_listener_with_callback("abort", on_abort.as_ref().unchecked_ref());
}
