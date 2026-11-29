import { groupCode, nameProblem } from './confirmRules';

describe('groupCode', () => {
  it('splits a code into threes', () => {
    expect(groupCode('042917')).toBe('042 917');
  });
});

describe('nameProblem', () => {
  it.each([
    ['Galaxy S21 FE', null],
    ['   ', 'Give the phone a name.'],
    ['x'.repeat(41), 'Keep it under 40 characters.'],
  ])('checks %j', (name, problem) => {
    expect(nameProblem(name)).toBe(problem);
  });
});
