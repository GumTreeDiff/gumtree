using System;

namespace Sample {
    public class Greeter<T> where T : new() {
        public string Name { get; set; } = "you";
        public string Greet() => $"hello {Name}";
    }
}
