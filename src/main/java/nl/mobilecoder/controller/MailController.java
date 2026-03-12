package nl.mobilecoder.controller;

import jakarta.servlet.http.HttpSession;
import nl.mobilecoder.model.EmailMessage;
import nl.mobilecoder.service.MailService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/mail")
public class MailController {

    private final MailService mailService;

    public MailController(MailService mailService) {
        this.mailService = mailService;
    }

    @GetMapping("/login")
    public String loginPage(@RequestParam(required = false) String error, Model model) {
        if ("1".equals(error)) {
            model.addAttribute("error", "Invalid credentials");
        }
        return "login";
    }

    @PostMapping("/login")
    public String login(@RequestParam String username, @RequestParam String password,
                        HttpSession session) {
        System.out.println("Login attempt for user: [" + username + "] pass length: " + password.length());
        if (mailService.authenticate(username, password)) {
            System.out.println("Login SUCCESS for user: " + username);
            session.setAttribute("mailUser", username);
            session.setAttribute("mailPass", password);
            return "redirect:/mail/inbox";
        }
        System.out.println("Login FAILED for user: " + username);
        return "redirect:/mail/login?error=1";
    }

    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/mail/login";
    }

    @GetMapping("/inbox")
    public String inbox(Model model, HttpSession session) {
        String user = (String) session.getAttribute("mailUser");
        String pass = (String) session.getAttribute("mailPass");
        List<EmailMessage> messages = mailService.getInbox(user, pass);
        model.addAttribute("messages", messages);
        model.addAttribute("emailAddress", user + "@mobilecoder.nl");
        return "inbox";
    }

    @GetMapping("/read/{messageNumber}")
    public String readMessage(@PathVariable int messageNumber, Model model, HttpSession session) {
        String user = (String) session.getAttribute("mailUser");
        String pass = (String) session.getAttribute("mailPass");
        EmailMessage msg = mailService.getMessage(user, pass, messageNumber);
        if (msg == null) {
            return "redirect:/mail/inbox";
        }
        model.addAttribute("msg", msg);
        model.addAttribute("emailAddress", user + "@mobilecoder.nl");
        return "read";
    }

    @PostMapping("/delete/{messageNumber}")
    public String deleteMessage(@PathVariable int messageNumber, HttpSession session) {
        String user = (String) session.getAttribute("mailUser");
        String pass = (String) session.getAttribute("mailPass");
        mailService.deleteMessage(user, pass, messageNumber);
        return "redirect:/mail/inbox";
    }

    @GetMapping("/compose")
    public String compose(Model model, HttpSession session) {
        model.addAttribute("emailAddress", session.getAttribute("mailUser") + "@mobilecoder.nl");
        return "compose";
    }

    @PostMapping("/send")
    public String send(@RequestParam String to, @RequestParam String subject,
                       @RequestParam String body, HttpSession session, RedirectAttributes redirect) {
        String user = (String) session.getAttribute("mailUser");
        String pass = (String) session.getAttribute("mailPass");
        try {
            mailService.sendMessage(user, pass, to, subject, body);
            redirect.addFlashAttribute("success", "Email sent successfully");
        } catch (Exception e) {
            redirect.addFlashAttribute("error", "Failed to send: " + e.getMessage());
        }
        return "redirect:/mail/inbox";
    }

    @GetMapping("/reply/{messageNumber}")
    public String reply(@PathVariable int messageNumber, Model model, HttpSession session) {
        String user = (String) session.getAttribute("mailUser");
        String pass = (String) session.getAttribute("mailPass");
        EmailMessage msg = mailService.getMessage(user, pass, messageNumber);
        if (msg == null) return "redirect:/mail/inbox";
        model.addAttribute("to", msg.getFrom().replaceAll(".*<(.+)>.*", "$1"));
        model.addAttribute("subject", msg.getSubject().startsWith("Re:") ? msg.getSubject() : "Re: " + msg.getSubject());
        model.addAttribute("body", "\n\n--- Original message ---\n" + (msg.getBody() != null ? msg.getBody() : ""));
        model.addAttribute("emailAddress", user + "@mobilecoder.nl");
        return "compose";
    }
}
