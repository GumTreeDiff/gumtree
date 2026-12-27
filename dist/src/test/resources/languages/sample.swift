import Foundation

struct Greeter {
    let name: String
    func greet(loud: Bool = false) -> String {
        guard loud else { return "hello \(name)" }
        return name.uppercased()
    }
}
