import { DEFAULT_LIMITS, planKeep } from './keepPlan';

const MIB = 1024 * 1024;
const limits = { maxFileBytes: 100, maxTotalBytes: 300 };

describe('planKeep', () => {
  it('defaults to 512 MiB for a file and 2 GiB in all', () => {
    expect(DEFAULT_LIMITS).toEqual({ maxFileBytes: 512 * MIB, maxTotalBytes: 2048 * MIB });
  });

  it('keeps a transfer that fits beside the rest', () => {
    expect(planKeep([{ id: 'a', bytes: 100, at: 1 }], [50, 100], limits)).toEqual({
      keep: true,
      evict: [],
    });
  });

  it('skips a transfer with a file over the limit, keeping nothing of it', () => {
    expect(planKeep([], [10, 101], limits)).toEqual({
      keep: false,
      reason: expect.stringContaining('a file is over') as string,
    });
  });

  it('skips a transfer bigger than everything may be', () => {
    expect(planKeep([], [100, 100, 100, 1], limits)).toMatchObject({ keep: false });
  });

  it('lets the oldest transfers go until the new one fits', () => {
    const kept = [
      { id: 'newer', bytes: 100, at: 3 },
      { id: 'oldest', bytes: 100, at: 1 },
      { id: 'older', bytes: 100, at: 2 },
    ];
    expect(planKeep(kept, [100, 90], limits)).toEqual({ keep: true, evict: ['oldest', 'older'] });
  });
});
