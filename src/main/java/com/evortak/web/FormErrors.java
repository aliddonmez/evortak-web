package com.evortak.web;

import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

public interface FormErrors {
    String formPage(Principal principal, Model model);

    @ExceptionHandler({IllegalArgumentException.class, MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    default String invalid(Exception error, Principal principal, Model model) {
        String message;
        if (error instanceof MissingServletRequestParameterException missing) {
            message = "dueDate".equals(missing.getParameterName())
                    ? "Görev tarihi gereklidir." : "Lütfen zorunlu alanları doldurun.";
        } else if (error instanceof MethodArgumentTypeMismatchException mismatch) {
            message = "dueDate".equals(mismatch.getName())
                    ? "Geçerli bir görev tarihi girin." : "Geçerli bir kayıt veya üye seçin.";
        } else {
            message = error.getMessage();
        }
        model.addAttribute("formError", message);
        return formPage(principal, model);
    }
}
