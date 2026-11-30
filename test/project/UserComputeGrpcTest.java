package project;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import network.UserCompute.ComputeRequest;
import network.UserCompute.ComputeResponse;
import network.UserComputeServiceImpl;
import user.UserComputeEngAPI;
import user.UserComputeResponse;

public class UserComputeGrpcTest {
    @Test
    public void computeSendsRequestAndReturnsResponse() {
        AtomicReference<String> receivedInput = new AtomicReference<>();

        AtomicReference<String> receivedDestination = new AtomicReference<>();

        String msg = "test-msg";

        UserComputeEngAPI api = request -> {
            try {
                receivedInput.set(Files.readString(Path.of(request.getSource().getPath())));

            } catch (IOException exception) {
                throw new UncheckedIOException(exception);
            }

            receivedDestination.set(request.getDestination().getPath());

            return new UserComputeResponse(List.of(-1, 17, 5), msg);
        };

        UserComputeServiceImpl service = new UserComputeServiceImpl(api);

        RecordingObserver observer = new RecordingObserver();

        service.compute(ComputeRequest.newBuilder().addAllInts(List.of("1", "17", "25")).build(), observer);

        assertTrue(observer.completed);
        assertEquals(null, observer.error);
        assertTrue(observer.response.getIsSuccess());

        // verify that the server has the correct data
        assertEquals("1,17,25", receivedInput.get());

        // verify that a temporary output file was made
        assertTrue(receivedDestination.get().endsWith(".txt"));

        // verify the results are correct
        assertEquals(List.of(-1, 17, 5), observer.response.getResultsList());
    }

    @Test
    public void rejectsInvalidInteger() {
        UserComputeEngAPI api = request -> new UserComputeResponse(List.of(2), "test-msg");
        UserComputeServiceImpl service = new UserComputeServiceImpl(api);

        RecordingObserver observer = new RecordingObserver();

        service.compute(ComputeRequest.newBuilder().addInts("not-a-number").build(), observer);

        assertFalse(observer.completed);

        assertEquals(Status.Code.INVALID_ARGUMENT, Status.fromThrowable(observer.error).getCode());
    }

    // extra debugging info for observer
    private static final class RecordingObserver implements StreamObserver<ComputeResponse> {
        private ComputeResponse response;
        private Throwable error;
        private boolean completed;

        @Override
        public void onNext(ComputeResponse value) {
            response = value;
        }

        @Override
        public void onError(Throwable throwable) {
            error = throwable;
        }

        @Override
        public void onCompleted() {
            completed = true;
        }
    }
}
