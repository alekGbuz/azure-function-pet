package com.chtrembl.petstore.function;

import com.azure.core.util.BinaryData;
import com.azure.storage.blob.BlobClient;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.BlobServiceClient;
import com.azure.storage.blob.BlobServiceClientBuilder;
import com.azure.storage.blob.models.BlobHttpHeaders;
import com.chtrembl.petstore.function.model.OrderRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.microsoft.azure.functions.ExecutionContext;
import com.microsoft.azure.functions.annotation.FunctionName;
import com.microsoft.azure.functions.annotation.ServiceBusQueueTrigger;

public class OrderItemsReserverFunction {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final int MAX_UPLOAD_ATTEMPTS = 3;

    @FunctionName("reserveOrderItems")
    public void run(
            @ServiceBusQueueTrigger(
                    name = "message",
                    queueName = "%SERVICE_BUS_QUEUE_NAME%",
                    connection = "SERVICE_BUS_CONNECTION_STRING")
            String orderJson,
            final ExecutionContext context) {

        if (orderJson == null || orderJson.isBlank()) {
            throw new IllegalArgumentException("Service Bus message body is empty");
        }

        try {
            OrderRequest orderRequest = MAPPER.readValue(orderJson, OrderRequest.class);
            if (orderRequest.getId() == null || orderRequest.getId().isBlank()) {
                throw new IllegalArgumentException("Order id (session id) is required");
            }

            String connectionString = System.getenv("AzureWebJobsStorage");
            String containerName = System.getenv("BLOB_CONTAINER_NAME");

            BlobServiceClient blobServiceClient = new BlobServiceClientBuilder()
                    .connectionString(connectionString)
                    .buildClient();

            BlobContainerClient containerClient = blobServiceClient.getBlobContainerClient(containerName);
            if (!containerClient.exists()) {
                containerClient.create();
            }

            String blobName = orderRequest.getId() + ".json";
            BlobClient blobClient = containerClient.getBlobClient(blobName);
            byte[] jsonBytes = MAPPER.writeValueAsBytes(orderRequest);

            uploadWithRetry(blobClient, jsonBytes, blobName, context);

        } catch (IllegalArgumentException e) {
            context.getLogger().severe("Invalid message, sending to DLQ: " + e.getMessage());
            throw e;
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            context.getLogger().severe("Unexpected error processing order: " + e.getMessage());
            throw new RuntimeException("Failed to process order reservation", e);
        }
    }

    private void uploadWithRetry(BlobClient blobClient, byte[] jsonBytes, String blobName,
            ExecutionContext context) {
        Exception lastException = null;
        for (int attempt = 1; attempt <= MAX_UPLOAD_ATTEMPTS; attempt++) {
            try {
                blobClient.upload(BinaryData.fromBytes(jsonBytes), true);
                blobClient.setHttpHeaders(new BlobHttpHeaders().setContentType("application/json"));
                context.getLogger().info("Uploaded blob: " + blobName + " (attempt " + attempt + ")");
                return;
            } catch (Exception e) {
                lastException = e;
                context.getLogger().warning("Blob upload attempt " + attempt + "/" + MAX_UPLOAD_ATTEMPTS
                        + " failed for " + blobName + ": " + e.getMessage());
                if (attempt < MAX_UPLOAD_ATTEMPTS) {
                    try {
                        Thread.sleep(1000L * attempt);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException("Upload interrupted", ie);
                    }
                }
            }
        }
        throw new RuntimeException(
                "Blob upload failed after " + MAX_UPLOAD_ATTEMPTS + " attempts for " + blobName,
                lastException);
    }
}
