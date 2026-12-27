interface Shape<T> { readonly name: string; area?(): T }

export enum Color { Red = 1, Green }

export function largest<T extends Shape<number>>(shapes: T[]): T | undefined {
  return shapes.filter((s): s is T => !!s.area)[0] as T;
}
