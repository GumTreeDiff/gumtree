package sample

import groovy.transform.CompileStatic

@CompileStatic
class Greeter implements Runnable {
    String name = 'you'
    def words = [hello: 1, 'good bye': 2]

    void run() {
        words.each { word, count -> println "$word ${name.toUpperCase()} x$count" }
    }
}

def pattern = ~/a+b/
def result = [1, 2, 3].findAll { it % 2 }.collect { it ** 2 } ?: []
assert 'aab' ==~ pattern && result?.size() == 2
