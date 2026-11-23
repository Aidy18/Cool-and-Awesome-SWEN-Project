package network;

import java.io.IOException;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import io.grpc.Grpc;
import io.grpc.InsecureServerCredentials;
import io.grpc.Server;
import io.grpc.protobuf.services.ProtoReflectionService;
import user.UserComputeEngAPI;

public class GrpcServer {
    private final Server server;
    public static final int DEFAULT_PORT = 50051;

    public GrpcServer(int port, UserComputeEngAPI api) {
        Objects.requireNonNull(api, "UserComputeEng API cannot be null");
        
        if(port < 0 || port > 65535) {
            throw new IllegalArgumentException("Invalid port: " + port);
        }

        server = Grpc.newServerBuilderForPort(port, InsecureServerCredentials.create())
                .addService(new UserComputeServiceImpl(api))
                .addService(ProtoReflectionService.newInstance())
                .build();
    }

    public GrpcServer start() throws IOException {
        server.start();
        return this;
    }

    public int getPort() {
        return server.getPort();
    }

    public void shutdown() throws InterruptedException {
        server.shutdown();
        if (!server.awaitTermination(30, TimeUnit.SECONDS)) {
            server.shutdownNow();
        }
    }
    
    public void awaitTermination() throws InterruptedException {
        server.awaitTermination();
    }

    public boolean isShutdown() {
        return server.isShutdown();
    }
}
