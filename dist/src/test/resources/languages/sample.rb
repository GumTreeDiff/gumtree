module Sample
  class Greeter < Base
    attr_reader :name

    def greet(times: 1)
      times.times { |i| puts "hello #{@name} #{i}" }
    end
  end
end
