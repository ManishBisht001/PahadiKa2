package com.pahadika.api.admin;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pahadika.api.admin.AdminDeskDtos.PublicQuizQuestion;
import com.pahadika.api.admin.AdminDeskDtos.QuizOptionWrite;
import com.pahadika.api.admin.AdminDeskDtos.QuizQuestionWrite;
import com.pahadika.api.common.api.ApiException;
import java.util.List;
import java.util.Arrays;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class AdminDeskServiceTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final AdminDeskService service = new AdminDeskService(jdbc);

    @Test
    void quizQuestionNeedsExactlyOneCorrectOptionBeforeItCanBeStored() {
        UUID categoryId = UUID.randomUUID();
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), eq(categoryId))).thenReturn(true);
        QuizQuestionWrite invalid = new QuizQuestionWrite(categoryId, "EASY", "Question?", "", "DRAFT",
                List.of(new QuizOptionWrite("One", false), new QuizOptionWrite("Two", false)));

        assertThrows(ApiException.class, () -> service.saveQuizQuestion(null, invalid));

        verify(jdbc, never()).update(anyString(), org.mockito.ArgumentMatchers.<Object[]>any());
    }

    @Test
    void publicQuizQuestionResponseHasNoCorrectAnswerOrExplanationFields() {
        List<String> fields = Arrays.stream(PublicQuizQuestion.class.getRecordComponents()).map(component -> component.getName()).toList();

        assertFalse(fields.contains("correct"));
        assertFalse(fields.contains("correctOptionId"));
        assertFalse(fields.contains("explanation"));
    }
}
