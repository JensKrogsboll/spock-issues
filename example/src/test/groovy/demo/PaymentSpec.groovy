package demo
import spock.lang.*

@Issue('PAY-100')
class PaymentSpec extends Specification {
    @Issue(['PAY-123', 'PAY-124'])
    def 'valid amount #amount is accepted'() {
        expect: amount > 0
        where: amount << [1, 25, 100]
    }
    @Issue('PAY-125')
    def 'zero is rejected'() {
        expect: !(0 > 0)
    }
    @Ignore('example skipped feature')
    @Issue('PAY-126')
    def 'future payment method'() { expect: true }
}
