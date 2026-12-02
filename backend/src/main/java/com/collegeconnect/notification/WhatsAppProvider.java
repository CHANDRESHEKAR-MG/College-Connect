package com.collegeconnect.notification;

public interface WhatsAppProvider {

    SendResult send(SendRequest request);

    default SendResult sendText(TextRequest request) {
        throw new UnsupportedOperationException("Session text replies are not supported");
    }

    default DownloadedMedia downloadMedia(String mediaId) {
        throw new UnsupportedOperationException("WhatsApp media download is not supported");
    }

    record SendRequest(
            String recipient,
            String templateName,
            String payloadJson,
            String correlationId) {}

    record SendResult(String providerMessageId, Integer httpStatus) {}

    record TextRequest(String recipient, String text, String correlationId) {}

    record DownloadedMedia(String mediaType, String fileName, byte[] content) {}
}
