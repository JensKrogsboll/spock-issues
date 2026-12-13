package demo
import spock.lang.*

@Issue('ESCAPE-1')
class HtmlEscapingSpec extends Specification {
    @Issue('ESCAPE-2')
    def 'amount > 0 & amount < 100 is valid'() {
        expect: true
    }
}
