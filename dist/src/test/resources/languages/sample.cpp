#include <vector>

namespace shapes {
template <typename T>
class Stack : public Base<T> {
public:
    explicit Stack(int size = 10) : size_(size) {}
    virtual ~Stack() = default;
    T operator[](int i) const { return items_.at(i); }

private:
    std::vector<T> items_;
    int size_;
};
}

int main() {
    auto add = [](auto a, auto b) { return a + b; };
    try {
        for (const auto &i : std::vector<int>{1, 2, 3})
            add(i, 2);
    } catch (const std::exception &e) {
        return 1;
    }
    return 0;
}
