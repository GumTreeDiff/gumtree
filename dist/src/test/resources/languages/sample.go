package main

import "fmt"

type Point struct{ X, Y int }

func (p *Point) Sum() (int, error) {
	go func() { fmt.Println("x") }()
	return p.X + p.Y, nil
}
