/*
 * Alice's Simple Quiz Maker
 * Copyright (C) 2026 Miss Alice & Saidone
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package org.saidone.quizmaker.i18n;

import jakarta.servlet.http.HttpServletRequest;
import lombok.val;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.util.UriComponentsBuilder;

@ControllerAdvice(assignableTypes = {
        org.saidone.quizmaker.controller.StudentWebController.class,
        org.saidone.quizmaker.controller.StudentBadgeWebController.class,
        org.saidone.quizmaker.controller.TeacherAuthWebController.class,
        org.saidone.quizmaker.controller.TeacherDashboardWebController.class,
        org.saidone.quizmaker.controller.PublicQuizWebController.class,
        org.saidone.quizmaker.controller.TeacherPublicQuizWebController.class,
        org.springframework.boot.webmvc.autoconfigure.error.BasicErrorController.class
})
public class I18nModelAdvice {
    @ModelAttribute
    public void messages(Model model, HttpServletRequest request) {
        model.addAttribute("clientMessages", Messages.clientMessages());
        val language = Messages.locale().getLanguage();
        model.addAttribute("interfaceLanguage", language);
        model.addAttribute("interfaceDirection", "ar".equals(language) ? "rtl" : "ltr");
        val uri = UriComponentsBuilder.fromPath(request.getRequestURI()).query(request.getQueryString());
        model.addAttribute("italianLanguageUrl", uri.cloneBuilder().replaceQueryParam("lang", "it").build(true).toUriString());
        model.addAttribute("englishLanguageUrl", uri.cloneBuilder().replaceQueryParam("lang", "en").build(true).toUriString());
    }
}
