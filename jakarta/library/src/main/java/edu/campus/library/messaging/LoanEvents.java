package edu.campus.library.messaging;

import edu.campus.library.domain.Loan;
import jakarta.annotation.Resource;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.jms.JMSContext;
import jakarta.jms.JMSDestinationDefinition;
import jakarta.jms.Queue;

@ApplicationScoped
@JMSDestinationDefinition(
        name = "java:/jms/queue/LibraryLoanEvents",
        interfaceName = "jakarta.jms.Queue",
        destinationName = "LibraryLoanEvents")
public class LoanEvents {

    @Inject
    private JMSContext jmsContext;

    @Resource(lookup = "java:/jms/queue/LibraryLoanEvents")
    private Queue loanQueue;

    public void loanCreated(Loan loan) {
        String message = "loanCreated id=" + loan.getId()
                + " bookId=" + loan.getBook().getId()
                + " memberId=" + loan.getMember().getId();
        jmsContext.createProducer().send(loanQueue, message);
    }
}
