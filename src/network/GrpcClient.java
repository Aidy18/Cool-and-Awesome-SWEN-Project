package network;

import java.util.List;
import java.util.concurrent.TimeUnit;

import io.grpc.Channel;
import io.grpc.Grpc;
import io.grpc.InsecureChannelCredentials;
import io.grpc.ManagedChannel;
import network.UserCompute.ComputeRequest;
import network.UserCompute.ComputeResponse;
import network.UserComputeServiceGrpc.UserComputeServiceBlockingStub;

public class GrpcClient {
    private final UserComputeServiceBlockingStub blockingStub;

    public GrpcClient(Channel channel) {
        blockingStub = UserComputeServiceGrpc.newBlockingStub(channel);
    }

    public ComputeResponse compute(List<String> ints) {        
        ComputeRequest request = ComputeRequest.newBuilder()
                .addAllInts(ints)
                .build();
        ComputeResponse response;
        response = blockingStub.compute(request);
        
        return response;
    }
    
    public static void main(String[] args) throws Exception {
        String target = "localhost:50051";

        ManagedChannel channel = Grpc.newChannelBuilder(target, InsecureChannelCredentials.create())
                .build();
        try {
            GrpcClient client = new GrpcClient(channel);
            client.compute(null);
        } finally {
            channel.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
        }
    }
}
