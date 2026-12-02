package com.example.rankisa.controller;

import com.example.rankisa.service.ExamAccessService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class DiscountCodeAdminController {
    private final ExamAccessService examAccessService;

    public DiscountCodeAdminController(ExamAccessService examAccessService) {
        this.examAccessService = examAccessService;
    }

    @GetMapping("/admin/discount-codes")
    public String discountCodes(Model model) {
        model.addAttribute("codes", examAccessService.discountCodes());
        model.addAttribute("activeSection", "discount-codes");
        return "admin-discount-codes";
    }

    @PostMapping("/admin/discount-codes")
    public String create(@RequestParam String code,
                         @RequestParam int discountPercent,
                         @RequestParam(required = false) String maxRedemptions,
                         RedirectAttributes redirectAttributes) {
        try {
            Integer redemptionLimit = null;
            if (maxRedemptions != null && !maxRedemptions.isBlank()) {
                try {
                    redemptionLimit = Integer.valueOf(maxRedemptions.trim());
                } catch (NumberFormatException exception) {
                    throw new IllegalArgumentException("Maximum redemptions must be a whole number.");
                }
            }
            examAccessService.createDiscountCode(code, discountPercent, redemptionLimit);
            redirectAttributes.addFlashAttribute("discountMessage", "Discount code created.");
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("discountError", exception.getMessage());
        }
        return "redirect:/admin/discount-codes";
    }

    @PostMapping("/admin/discount-codes/{code}/active")
    public String setActive(@PathVariable String code, @RequestParam boolean active, RedirectAttributes redirectAttributes) {
        try {
            examAccessService.setDiscountCodeActive(code, active);
            redirectAttributes.addFlashAttribute("discountMessage", active ? "Discount code activated." : "Discount code deactivated.");
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("discountError", exception.getMessage());
        }
        return "redirect:/admin/discount-codes";
    }
}
