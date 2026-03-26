package com.snowvictor.renthousebackend.common.notification;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NotificationAppServiceTest {

    @Test
    void sendAppointmentMessageShouldUseEventSpecificBizTypeForDeduplication() {
        MessagePersistenceService persistenceService = mock(MessagePersistenceService.class);
        NotificationAppService service = new NotificationAppService(persistenceService);

        when(persistenceService.existsMessage(100L, "APPOINTMENT_CREATED", 200L)).thenReturn(false);
        when(persistenceService.existsMessage(100L, "APPOINTMENT_CONFIRMED", 200L)).thenReturn(false);
        when(persistenceService.saveMessage(org.mockito.ArgumentMatchers.any(MessageEntity.class)))
                .thenReturn(1000L, 1001L);

        Long createdId = service.sendAppointmentMessage(
                100L, "APPOINTMENT_CREATED", 200L, "created", "created content", null);
        Long confirmedId = service.sendAppointmentMessage(
                100L, "APPOINTMENT_CONFIRMED", 200L, "confirmed", "confirmed content", null);

        assertThat(createdId).isEqualTo(1000L);
        assertThat(confirmedId).isEqualTo(1001L);

        ArgumentCaptor<MessageEntity> captor = ArgumentCaptor.forClass(MessageEntity.class);
        verify(persistenceService).existsMessage(100L, "APPOINTMENT_CREATED", 200L);
        verify(persistenceService).existsMessage(100L, "APPOINTMENT_CONFIRMED", 200L);
        verify(persistenceService, org.mockito.Mockito.times(2)).saveMessage(captor.capture());

        assertThat(captor.getAllValues())
                .extracting(MessageEntity::getBizType, MessageEntity::getBizId, MessageEntity::getType)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("APPOINTMENT_CREATED", 200L, "APPOINTMENT"),
                        org.assertj.core.groups.Tuple.tuple("APPOINTMENT_CONFIRMED", 200L, "APPOINTMENT")
                );
    }

    @Test
    void sendNotificationShouldSkipNullRequestSafely() {
        MessagePersistenceService persistenceService = mock(MessagePersistenceService.class);
        NotificationAppService service = new NotificationAppService(persistenceService);

        Long messageId = service.sendNotification(null);

        assertThat(messageId).isNull();
        verify(persistenceService, never()).saveMessage(org.mockito.ArgumentMatchers.any(MessageEntity.class));
        verify(persistenceService, never()).existsMessage(eq(null), eq(null), eq(null));
    }
}
