package edu.campus.library.messaging;

import edu.campus.library.service.VirtualEmailService;
import jakarta.ejb.ActivationConfigProperty;
import jakarta.ejb.MessageDriven;
import jakarta.inject.Inject;
import jakarta.jms.JMSException;
import jakarta.jms.JMSRuntimeException;
import jakarta.jms.Message;
import jakarta.jms.MessageListener;
import java.util.logging.Level;
import java.util.logging.Logger;

@MessageDriven(activationConfig = {
        @ActivationConfigProperty(propertyName = "destinationLookup",
                propertyValue = "java:/jms/queue/LibraryLoanEvents"),
        @ActivationConfigProperty(propertyName = "destinationType",
                propertyValue = "jakarta.jms.Queue")
})
public class LoanEventListener implements MessageListener {

    private static final Logger LOG = Logger.getLogger(LoanEventListener.class.getName());

    @Inject
    private VirtualEmailService emailService;

    @Override
    public void onMessage(Message message) {
        try {
            String body = message.getBody(String.class);
            LOG.info("LoanEventListener received: " + body);
            emailService.sendLoanEmail(body);
        } catch (JMSException e) {
            LOG.log(Level.SEVERE, "Unable to read loan event message", e);
            throw new JMSRuntimeException("Unable to read loan event message", null, e);
        }
    }
}
