package com.learning.dictation;

import static org.assertj.core.api.Assertions.assertThat;

import com.learning.dictation.controller.ApiController;
import com.learning.dictation.service.AttemptService;
import com.learning.dictation.service.LessonService;
import com.learning.dictation.service.PracticeOwner;
import com.learning.dictation.service.impl.AttemptServiceImpl;
import com.learning.dictation.service.impl.LessonServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;

class ServiceBoundaryTest {
    @Test void keepsRepositoriesOutOfControllerAndHttpTypesOutOfServices() {
        assertThat(ApiController.class.getDeclaredFields()).extracting(field -> field.getType().getName())
                .containsExactly(LessonService.class.getName(), AttemptService.class.getName());
        for (var method : ApiController.class.getDeclaredMethods()) {
            assertThat(method.getReturnType()).isEqualTo(ResponseEntity.class);
        }
        for (Class<?> service : new Class<?>[]{LessonServiceImpl.class, AttemptServiceImpl.class}) {
            for (var method : service.getDeclaredMethods()) {
                assertThat(method.getReturnType().getName()).doesNotStartWith("org.springframework.http.").doesNotStartWith("jakarta.servlet.");
                for (Class<?> parameter : method.getParameterTypes()) {
                    assertThat(parameter.getName()).doesNotStartWith("org.springframework.http.").doesNotStartWith("jakarta.servlet.");
                }
            }
        }
    }

    @Test void declaresReadOnlyTransactionsForReadsAndWriteTransactionForSubmission() throws Exception {
        var source = new AnnotationTransactionAttributeSource();
        for (var method : LessonService.class.getDeclaredMethods()) {
            var transaction = source.getTransactionAttribute(method, LessonServiceImpl.class);
            assertThat(transaction).isNotNull();
            assertThat(transaction.isReadOnly()).isTrue();
        }
        var history = source.getTransactionAttribute(AttemptService.class.getMethod("history", PracticeOwner.class, int.class, int.class), AttemptServiceImpl.class);
        var submit = source.getTransactionAttribute(AttemptService.class.getMethod("submit", String.class, String.class, PracticeOwner.class), AttemptServiceImpl.class);
        var claim = source.getTransactionAttribute(AttemptService.class.getMethod("claimGuestAttempts", String.class, String.class), AttemptServiceImpl.class);
        assertThat(history).isNotNull();
        assertThat(submit).isNotNull();
        assertThat(claim).isNotNull();
        assertThat(history.isReadOnly()).isTrue();
        assertThat(submit.isReadOnly()).isFalse();
        assertThat(claim.isReadOnly()).isFalse();
    }
}
