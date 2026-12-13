package demo
import spock.lang.*

class ChildSpec extends BaseSpec {
    @Issue('CHILD-1')
    def 'child feature inherits base issue'() { expect: true }
}
