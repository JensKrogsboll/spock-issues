package demo
import spock.lang.*

@Issue('FAIL-1')
class FailingSpec extends Specification {
    @Issue('FAIL-2')
    def 'deliberately failing feature'() {
        expect: false
    }
}
