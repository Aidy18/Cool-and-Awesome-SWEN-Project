package network;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import network.UserCompute.ComputeRequest;
import network.UserCompute.ComputeResponse;
import network.UserComputeServiceGrpc.UserComputeServiceBlockingStub;

public class GrpcClient implements AutoCloseable{
    private final ManagedChannel channel;
    private final UserComputeServiceBlockingStub blockingStub;

    public GrpcClient(String host, int port) {
        Objects.requireNonNull(host, "Host cannot be null");
        if(host.isBlank()) {
            throw new IllegalArgumentException("Host cannot be blank");
        }
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Port must be between 1 and 65535");
        }
        channel = ManagedChannelBuilder
                .forAddress(host, port)
                .usePlaintext()
                .build();
        blockingStub = UserComputeServiceGrpc.newBlockingStub(channel);
    }

    public ComputeResponse compute(List<String> ints) {
        Objects.requireNonNull(ints, "Inputs cannot be null");
        ComputeRequest request = ComputeRequest.newBuilder().addAllInts(ints).build();
        
        return blockingStub.compute(request);
    }
    
    @Override
    public void close() throws InterruptedException {
        channel.shutdown();
        if(!channel.awaitTermination(5, TimeUnit.SECONDS)) {
            channel.shutdownNow();
        }
    }
}
