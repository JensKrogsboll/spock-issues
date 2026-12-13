package demo
import spock.lang.*
class OtherSpec extends Specification {
    @Issue('PAY-123')
    def 'another issue association'() { expect: true }
    def 'untagged feature'() { expect: true }
}
