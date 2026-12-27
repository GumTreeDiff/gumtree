type shape = Square of float | Empty

let rec sum = function
  | [] -> 0
  | x :: rest -> x + sum rest
