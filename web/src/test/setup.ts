import '@testing-library/jest-dom/vitest';

// jsdom has <dialog> but not its modal methods; these do what the tests rely on.
HTMLDialogElement.prototype.showModal = function showModal(this: HTMLDialogElement) {
  this.open = true;
};
HTMLDialogElement.prototype.close = function close(this: HTMLDialogElement) {
  this.open = false;
};
