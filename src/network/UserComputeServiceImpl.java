package network;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import network.UserCompute.ComputeRequest;
import network.UserComputeServiceGrpc.UserComputeServiceImplBase;
import user.Destination;
import user.Source;
import user.UserComputeEngAPI;
import user.UserComputeRequest;
import user.UserComputeResponse;
import network.UserCompute.ComputeResponse;

public final class UserComputeServiceImpl extends UserComputeServiceImplBase {
    private final UserComputeEngAPI userComputeAPI;

    public UserComputeServiceImpl(UserComputeEngAPI userComputeAPI) {
        this.userComputeAPI = Objects.requireNonNull(userComputeAPI, "User compute API cannot be null");
    }

    @Override
    public void compute(ComputeRequest request, StreamObserver<ComputeResponse> responseObserver) {

        if (request.getIntsCount() == 0) {
            responseObserver.onError(
                    Status.INVALID_ARGUMENT.withDescription("At least one integer is required").asRuntimeException());
            return;
        }

        Path inputPath = null;
        Path outputPath = null;

        try {
            List<String> numbers = request.getIntsList();

            // Validate every integer before creating the input file
            for (String number : numbers) {
                if (number == null || number.isBlank()) {
                    responseObserver.onError(
                            Status.INVALID_ARGUMENT
                            .withDescription("Input contains an empty integer")
                            .asRuntimeException()
                            );
                    return;
                }
                try {
                    Integer.parseInt(number);
                } catch(NumberFormatException e) {
                    responseObserver.onError(
                            Status.INVALID_ARGUMENT
                            .withDescription("Input contains an invalid integer")
                            .asRuntimeException()
                            );
                    return;
                }
            }

            // Create temporary files on the server.
            inputPath = Files.createTempFile("compute-input-", ".txt");
            outputPath = Files.createTempFile("compute-output-", ".txt");

            // Existing storage implementation expects comma-separated input.
            Files.writeString(inputPath, String.join(",", numbers));

            final String inputIdentifier = inputPath.toAbsolutePath().toString();

            final String outputIdentifier = outputPath.toAbsolutePath().toString();

            // Adapt the gRPC request to the existing UserComputeAPI.
            UserComputeRequest apiRequest = new UserComputeRequest() {

                @Override
                public Source getSource() {
                    return () -> inputIdentifier;
                }

                @Override
                public Destination getDestination() {
                    return () -> outputIdentifier;
                }

                @Override
                public String getDelimiter() {
                    return ",";
                }

                @Override
                public boolean useDefaultDelimiter() {
                    return true;
                }
            };

            UserComputeResponse apiResponse = Objects.requireNonNull(userComputeAPI.compute(apiRequest),
                    "User compute API returned null");

            ComputeResponse.Builder response = ComputeResponse.newBuilder().setIsSuccess(apiResponse.isSuccess());

            if (apiResponse.isSuccess()) {
                response.addAllResults(apiResponse.getResults());
            } else if (apiResponse.getMessage() != null) {
                response.setMsg(apiResponse.getMessage());
            }

            responseObserver.onNext(response.build());
            responseObserver.onCompleted();

        } catch (IllegalArgumentException exception) {

            responseObserver.onError(Status.INVALID_ARGUMENT.withDescription(exception.getMessage())
                    .withCause(exception).asRuntimeException());

        } catch (Exception exception) {

            responseObserver.onError(Status.INTERNAL.withDescription("Unable to process computation request")
                    .withCause(exception).asRuntimeException());

        } finally {
            deleteTemporaryFile(inputPath);
            deleteTemporaryFile(outputPath);
        }
    }

    private void deleteTemporaryFile(Path path) {
        if (path != null) {
            try {
                Files.deleteIfExists(path);
            } catch (IOException exception) {
                System.err.println("Unable to delete temporary file: " + path);
            }
        }
    }
}
