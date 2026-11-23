package datastore;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import compute.eng.ComputationResult;
import io.grpc.stub.StreamObserver;
import network.Datastore.StorageReadRequest;
import network.Datastore.StorageReadResponse;
import network.Datastore.StorageUploadRequest;
import network.Datastore.StorageUploadResponse;
import network.Datastore.StorageWriteRequest;
import network.Datastore.StorageWriteResponse;
import network.StorageServiceGrpc.StorageServiceImplBase;
import user.Destination;
import user.Source;

public final class StorageServiceImpl extends StorageServiceImplBase {
    private final StorageComputeEngAPI storageAPI;

    private final ConcurrentMap<String, Path> uploadedFiles = new ConcurrentHashMap<>();

    private final ConcurrentMap<String, Path> outputFiles = new ConcurrentHashMap<>();

    public StorageServiceImpl(StorageComputeEngAPI storageAPI) {
        this.storageAPI = storageAPI;
    }

    @Override
    public void upload(StorageUploadRequest request, StreamObserver<StorageUploadResponse> responseObserver) {
        try {
            List<String> numbers = request.getIntsList();

            if (numbers.isEmpty()) {
                throw new IllegalArgumentException("No numbers were provided");
            }

            for (String value : numbers) {
                Integer.parseInt(value);
            }

            Path inputPath = Files.createTempFile("storage-input-", ".txt");

            Files.writeString(inputPath, String.join(",", numbers));

            String identifier = UUID.randomUUID().toString();

            uploadedFiles.put(identifier, inputPath);

            StorageUploadResponse response = StorageUploadResponse.newBuilder().setIsSuccess(true).setSource(identifier)
                    .build();

            responseObserver.onNext(response);
            responseObserver.onCompleted();

        } catch (Exception exception) {

            StorageUploadResponse response = StorageUploadResponse.newBuilder().setIsSuccess(false)
                    .setMessage(exception.getMessage()).build();

            responseObserver.onNext(response);
            responseObserver.onCompleted();
        }
    }

    @Override
    public void read(StorageReadRequest request, StreamObserver<StorageReadResponse> responseObserver) {
        try {
            Path inputPath = uploadedFiles.get(request.getSource());

            if (inputPath == null) {
                throw new IllegalArgumentException("Uploaded input was not found");
            }

            StoreRequest storageRequest = new StoreRequest() {

                @Override
                public Source getSource() {
                    return () -> inputPath.toString();
                }

                @Override
                public Destination getDestination() {
                    return null;
                }
            };

            IntData data = storageAPI.read(storageRequest);

            if (data == null) {
                throw new IllegalStateException("Storage API returned null");
            }

            List<String> values = data.getInts().stream().map(value -> value.toString()).toList();

            StorageReadResponse response = StorageReadResponse.newBuilder().setIsSuccess(true).addAllInts(values)
                    .build();

            responseObserver.onNext(response);
            responseObserver.onCompleted();

        } catch (Exception exception) {

            StorageReadResponse response = StorageReadResponse.newBuilder().setIsSuccess(false)
                    .setMessage(exception.getMessage()).build();

            responseObserver.onNext(response);
            responseObserver.onCompleted();
        }
    }

    @Override
    public void write(StorageWriteRequest request, StreamObserver<StorageWriteResponse> responseObserver) {
        try {
            String identifier = request.getDestination();

            Path outputPath = outputFiles.computeIfAbsent(identifier, key -> {
                try {
                    return Files.createTempFile("storage-output-", ".txt");
                } catch (Exception exception) {
                    throw new IllegalStateException(exception);
                }
            });

            StoreRequest storageRequest = new StoreRequest() {

                @Override
                public Source getSource() {
                    return null;
                }

                @Override
                public Destination getDestination() {
                    return () -> outputPath.toString();
                }
            };

            ComputationResult result = request::getGpf;
            boolean successful = storageAPI.write(storageRequest, request.getDelimiter(), result);

            StorageWriteResponse response = StorageWriteResponse.newBuilder().setIsSuccess(successful)
                    .setMessage(successful ? "" : "Storage write failed").build();

            responseObserver.onNext(response);
            responseObserver.onCompleted();

        } catch (Exception exception) {
            StorageWriteResponse response = StorageWriteResponse.newBuilder().setIsSuccess(false)
                    .setMessage(exception.getMessage()).build();
            responseObserver.onNext(response);
            responseObserver.onCompleted();
        }
    }

    public void cleanup() {
        System.out.println("Cleaning up storage files...");

        uploadedFiles.forEach((identifier, path) -> {
            try {
                Files.deleteIfExists(path);
            } catch (IOException exception) {
                System.err.println("Failed to delete uploaded file: " + path);
            }
        });

        outputFiles.forEach((identifier, path) -> {
            try {
                Files.deleteIfExists(path);
            } catch (IOException exception) {
                System.err.println("Failed to delete output file: " + path);
            }
        });

        uploadedFiles.clear();
        outputFiles.clear();

        System.out.println("Storage cleanup complete.");
    }
}
