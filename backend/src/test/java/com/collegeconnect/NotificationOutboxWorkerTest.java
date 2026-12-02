package com.collegeconnect;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

import com.collegeconnect.notification.NotificationDeliveryClaim;
import com.collegeconnect.notification.NotificationDeliveryService;
import com.collegeconnect.notification.NotificationOutboxWorker;
import com.collegeconnect.notification.WhatsAppProperties;
import com.collegeconnect.notification.WhatsAppProvider;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class NotificationOutboxWorkerTest {

    @Test
    void batchContinuesAfterSkippedOrTerminalEvent() {
        NotificationDeliveryService deliveryService = mock(NotificationDeliveryService.class);
        WhatsAppProvider provider = mock(WhatsAppProvider.class);
        WhatsAppProperties properties = new WhatsAppProperties();
        properties.setEnabled(true);
        properties.setBatchSize(2);
        NotificationDeliveryClaim claim = new NotificationDeliveryClaim(
                12L, 1, "919876543210", "TPL-ATT-ABSENT", "{}", "correlation");
        when(deliveryService.claimNext())
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(claim));
        when(provider.send(any())).thenReturn(
                new WhatsAppProvider.SendResult("wamid.accepted", 200));

        NotificationOutboxWorker worker =
                new NotificationOutboxWorker(deliveryService, provider, properties);
        worker.processBatch();

        verify(deliveryService, Mockito.times(2)).claimNext();
        verify(deliveryService).recordAccepted(
                Mockito.eq(claim),
                Mockito.argThat(result -> "wamid.accepted".equals(result.providerMessageId())));
    }

    @Test
    void disabledWorkerDoesNotClaimEvents() {
        NotificationDeliveryService deliveryService = mock(NotificationDeliveryService.class);
        WhatsAppProvider provider = mock(WhatsAppProvider.class);
        WhatsAppProperties properties = new WhatsAppProperties();

        NotificationOutboxWorker worker =
                new NotificationOutboxWorker(deliveryService, provider, properties);
        worker.processBatch();

        verify(deliveryService).recoverExpiredLeases();
        verify(deliveryService, Mockito.never()).claimNext();
    }
}
