type Props = { names: string[] };

export const List = ({ names }: Props) => (
  <ul className="list">{names.map((n) => <li key={n}>{n}</li>)}</ul>
);
