use std::fmt;

#[derive(Debug)]
enum Shape { Square(f64), Empty }

impl Shape {
    fn area(&self) -> f64 {
        match self { Shape::Square(s) => s * s, Shape::Empty => 0.0 }
    }
}
