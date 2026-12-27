import { a } from './a.js';

export class Counter extends a {
  #count = 0;
  async next(step = 1) {
    this.#count += step;
    return await Promise.resolve(`${this.#count}`);
  }
}

const f = ({ x, ...rest }) => x?.y ?? /a+b/g.test(rest);
