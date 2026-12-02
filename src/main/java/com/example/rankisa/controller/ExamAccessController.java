package com.example.rankisa.controller;

import com.example.rankisa.service.ExamAccessService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class ExamAccessController {
    private final ExamAccessService examAccessService;

    public ExamAccessController(ExamAccessService examAccessService) {
        this.examAccessService = examAccessService;
    }

    @PostMapping("/exam/access/code")
    public String applyCode(@RequestParam String examCode, @RequestParam String code, Authentication authentication,
                            RedirectAttributes redirectAttributes) {
        try {
            ExamAccessService.AccessQuote quote = examAccessService.applyCode(authentication.getName(), examCode, code);
            redirectAttributes.addFlashAttribute("accessMessage", quote.unlocked()
                    ? "Discount code applied. You can start the exam."
                    : "Code " + quote.discountCode() + " applied. Pay the remaining amount to start the exam.");
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("accessError", exception.getMessage());
        }
        return "redirect:/dashboard";
    }

    @PostMapping("/exam/access/pay")
    public String pay(@RequestParam String examCode, Authentication authentication, RedirectAttributes redirectAttributes) {
        try {
            ExamAccessService.AccessQuote quote = examAccessService.pay(authentication.getName(), examCode);
            redirectAttributes.addFlashAttribute("accessMessage", quote.awaitingReview()
                    ? "Payment submitted. Please wait while an administrator checks it and activates your exam."
                    : "The payment could not be submitted.");
        } catch (IllegalArgumentException | IllegalStateException exception) {
            redirectAttributes.addFlashAttribute("accessError", exception.getMessage());
        }
        return "redirect:/dashboard";
    }
}
