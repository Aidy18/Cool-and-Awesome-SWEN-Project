package datastore;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import compute.eng.ComputationResult;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import network.Datastore.StorageReadRequest;
import network.Datastore.StorageReadResponse;
import network.Datastore.StorageUploadRequest;
import network.Datastore.StorageUploadResponse;
import network.Datastore.StorageWriteRequest;
import network.Datastore.StorageWriteResponse;
import network.StorageServiceGrpc;

public final class StorageComputeGrpcAPI implements StorageComputeEngAPI, AutoCloseable {
    private final ManagedChannel channel;
    private final StorageServiceGrpc.StorageServiceBlockingStub stub;

    public StorageComputeGrpcAPI(String host, int port) {

        Objects.requireNonNull(host, "Host cannot be null");

        if (host.isBlank()) {
            throw new IllegalArgumentException("Host cannot be blank");
        }

        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Port must be between 1 and 65535");
        }

        channel = ManagedChannelBuilder.forAddress(host, port).usePlaintext().build();

        stub = StorageServiceGrpc.newBlockingStub(channel);
    }

    @Override
    public IntData read(StoreRequest request) {

        try {
            if (request == null || request.getSource() == null) {
                System.err.println("Storage read failed: request or source is null");
                return null;
            }

            String identifier = request.getSource().getPath();

            if (identifier == null || identifier.isBlank()) {
                System.err.println("Storage read failed: source identifier is blank");
                return null;
            }

            // Read the input file on the compute server.
            Path inputPath = Path.of(identifier);

            if (!Files.isRegularFile(inputPath)) {
                System.err.println("Storage read failed: input file does not exist: " + inputPath);
                return null;
            }

            if (!Files.isReadable(inputPath)) {
                System.err.println("Storage read failed: input file is not readable: " + inputPath);
                return null;
            }

            String contents = Files.readString(inputPath);

            if (contents.isBlank()) {
                System.err.println("Storage read failed: input file is empty");
                return null;
            }

            String[] tokens = contents.trim().split("[,\\s]+");

            List<String> numbers = new ArrayList<>();

            // Validate and normalize the integers.
            for (String token : tokens) {
                Integer number = Integer.parseInt(token);
                numbers.add(number.toString());
            }

            // Upload the input data to the storage process.
            StorageUploadResponse uploadResponse = stub
                    .upload(StorageUploadRequest.newBuilder().addAllInts(numbers).build());

            if (!uploadResponse.getIsSuccess()) {
                System.err.println("Storage upload failed: " + uploadResponse.getMessage());
                return null;
            }

            if (uploadResponse.getSource().isBlank()) {
                System.err.println("Storage upload failed: source path is blank");
                return null;
            }

            // Ask the storage process to read the uploaded data.
            StorageReadResponse response = stub
                    .read(StorageReadRequest.newBuilder().setSource(uploadResponse.getSource()).build());

            if (!response.getIsSuccess()) {
                System.err.println("Storage read failed: " + response.getMessage());
                return null;
            }

            List<Integer> values = response.getIntsList().stream().map(Integer::valueOf).toList();

            if (values.isEmpty()) {
                System.err.println("Storage read failed: no numbers were returned");
                return null;
            }

            return new IntData() {
                @Override
                public List<Integer> getInts() {
                    return values;
                }

                @Override
                public Integer getIntAt(int i) {
                    return values.get(i);
                }
            };

        } catch (Exception exception) {
            System.err.println("Remote storage read failed: " + exception.getClass().getSimpleName() + ": "
                    + exception.getMessage());
            exception.printStackTrace();
            return null;
        }
    }

    @Override
    public boolean write(StoreRequest request, String delimiter, ComputationResult result) {
        try {
            if (request == null || request.getDestination() == null || result == null) {
                System.err.println("Storage write failed: request, destination, or result is null");
                return false;
            }

            String identifier = request.getDestination().getPath();

            if (identifier == null || identifier.isBlank()) {
                System.err.println("Storage write failed: destination path is blank");
                return false;
            }

            StorageWriteResponse response = stub.write(StorageWriteRequest.newBuilder().setDestination(identifier)
                    .setGpf(result.getGreatestPrimeFactor()).setDelimiter(delimiter).build());

            if (!response.getIsSuccess()) {
                System.err.println("Storage write failed: " + response.getMessage());
                return false;
            }

            return true;

        } catch (Exception exception) {
            System.err.println("Remote storage write failed: " + exception.getClass().getSimpleName() + ": "
                    + exception.getMessage());

            exception.printStackTrace();
            return false;
        }
    }

    @Override
    public void close() throws InterruptedException {
        channel.shutdown();
        if (!channel.awaitTermination(5, TimeUnit.SECONDS)) {
            channel.shutdownNow();
        }
    }
}
