import { registerServiceWorker } from './register';

function fakeServiceWorker(result: Promise<unknown> = Promise.resolve({})) {
  const register = vi.fn(() => result);
  return {
    register,
    navigator: { serviceWorker: { register } as unknown as ServiceWorkerContainer },
  };
}

describe('registerServiceWorker', () => {
  it('registers the built worker in production', () => {
    const { register, navigator } = fakeServiceWorker();

    expect(registerServiceWorker({ production: true, navigator, url: '/sw.js' })).toBe(true);
    expect(register).toHaveBeenCalledWith('/sw.js');
  });

  it('does nothing while developing', () => {
    const { register, navigator } = fakeServiceWorker();

    expect(registerServiceWorker({ production: false, navigator, url: '/sw.js' })).toBe(false);
    expect(register).not.toHaveBeenCalled();
  });

  it('does nothing where the browser has no service workers', () => {
    expect(registerServiceWorker({ production: true, navigator: {}, url: '/sw.js' })).toBe(false);
  });

  it('only logs a failed registration', async () => {
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => undefined);
    const { navigator } = fakeServiceWorker(Promise.reject(new Error('blocked')));

    registerServiceWorker({ production: true, navigator, url: '/sw.js' });
    await vi.waitFor(() => {
      expect(warn).toHaveBeenCalledWith(
        'The service worker could not be registered',
        expect.any(Error),
      );
    });
    warn.mockRestore();
  });
});
