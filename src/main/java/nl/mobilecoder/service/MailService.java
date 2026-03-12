package nl.mobilecoder.service;

import jakarta.mail.*;
import jakarta.mail.internet.*;
import nl.mobilecoder.model.EmailMessage;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.*;

@Service
public class MailService {

    private static final String IMAP_HOST = "127.0.0.1";
    private static final int IMAP_PORT = 143;
    private static final String SMTP_HOST = "127.0.0.1";
    private static final int SMTP_PORT = 25;

    public boolean authenticate(String username, String password) {
        try {
            Store store = getImapStore(username, password);
            store.close();
            return true;
        } catch (Exception e) {
            System.err.println("IMAP auth failed: " + e.getMessage());
            return false;
        }
    }

    private Store getImapStore(String username, String password) throws MessagingException {
        Properties props = new Properties();
        props.put("mail.store.protocol", "imap");
        props.put("mail.imap.host", IMAP_HOST);
        props.put("mail.imap.port", String.valueOf(IMAP_PORT));
        Session session = Session.getInstance(props);
        Store store = session.getStore("imap");
        store.connect(IMAP_HOST, IMAP_PORT, username, password);
        return store;
    }

    public List<EmailMessage> getInbox(String username, String password) {
        List<EmailMessage> messages = new ArrayList<>();
        try {
            Store store = getImapStore(username, password);
            Folder inbox = store.getFolder("INBOX");
            inbox.open(Folder.READ_ONLY);
            Message[] msgs = inbox.getMessages();
            for (int i = msgs.length - 1; i >= 0; i--) {
                Message msg = msgs[i];
                EmailMessage em = new EmailMessage();
                em.setMessageNumber(msg.getMessageNumber());
                em.setSubject(msg.getSubject() != null ? msg.getSubject() : "(no subject)");
                em.setFrom(msg.getFrom() != null && msg.getFrom().length > 0
                    ? ((InternetAddress) msg.getFrom()[0]).toUnicodeString() : "unknown");
                em.setDate(msg.getSentDate());
                em.setSeen(msg.getFlags().contains(Flags.Flag.SEEN));
                messages.add(em);
            }
            inbox.close(false);
            store.close();
        } catch (Exception e) {
            e.printStackTrace();
        }
        return messages;
    }

    public EmailMessage getMessage(String username, String password, int messageNumber) {
        try {
            Store store = getImapStore(username, password);
            Folder inbox = store.getFolder("INBOX");
            inbox.open(Folder.READ_WRITE);
            Message msg = inbox.getMessage(messageNumber);
            msg.setFlag(Flags.Flag.SEEN, true);

            EmailMessage em = new EmailMessage();
            em.setMessageNumber(msg.getMessageNumber());
            em.setSubject(msg.getSubject() != null ? msg.getSubject() : "(no subject)");
            em.setFrom(msg.getFrom() != null && msg.getFrom().length > 0
                ? ((InternetAddress) msg.getFrom()[0]).toUnicodeString() : "unknown");
            em.setTo(msg.getRecipients(Message.RecipientType.TO) != null
                ? InternetAddress.toString(msg.getRecipients(Message.RecipientType.TO)) : "");
            em.setDate(msg.getSentDate());
            em.setBody(getTextContent(msg));
            em.setContentType(msg.getContentType());
            em.setSeen(true);

            inbox.close(false);
            store.close();
            return em;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public void deleteMessage(String username, String password, int messageNumber) {
        try {
            Store store = getImapStore(username, password);
            Folder inbox = store.getFolder("INBOX");
            inbox.open(Folder.READ_WRITE);
            Message msg = inbox.getMessage(messageNumber);
            msg.setFlag(Flags.Flag.DELETED, true);
            inbox.close(true);
            store.close();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void sendMessage(String username, String password, String to, String subject, String body) throws MessagingException {
        Properties props = new Properties();
        props.put("mail.smtp.host", SMTP_HOST);
        props.put("mail.smtp.port", String.valueOf(SMTP_PORT));
        props.put("mail.smtp.auth", "false");
        Session session = Session.getInstance(props);
        MimeMessage msg = new MimeMessage(session);
        msg.setFrom(new InternetAddress(username + "@mobilecoder.nl"));
        msg.setRecipients(Message.RecipientType.TO, InternetAddress.parse(to));
        msg.setSubject(subject);
        msg.setText(body, "utf-8");
        msg.setSentDate(new Date());
        Transport.send(msg);
    }

    private String getTextContent(Part part) throws MessagingException, IOException {
        if (part.isMimeType("text/plain")) {
            return (String) part.getContent();
        }
        if (part.isMimeType("text/html")) {
            return (String) part.getContent();
        }
        if (part.isMimeType("multipart/*")) {
            Multipart mp = (Multipart) part.getContent();
            String text = null;
            for (int i = 0; i < mp.getCount(); i++) {
                String s = getTextContent(mp.getBodyPart(i));
                if (s != null) {
                    if (mp.getBodyPart(i).isMimeType("text/plain")) return s;
                    text = s;
                }
            }
            return text;
        }
        return null;
    }
}
