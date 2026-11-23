package network;

import java.util.concurrent.TimeUnit;

import datastore.StorageComputeEngAPI;
import datastore.StorageComputeEngAPIImplementation;
import datastore.StorageServiceImpl;
import io.grpc.Server;
import io.grpc.ServerBuilder;

public class StorageServerMain {
    private static final int DEFAULT_PORT = 50052;

    private StorageServerMain() {
    }

    public static void main(String[] args) throws Exception {

        int port = args.length > 0 ? Integer.parseInt(args[0]) : DEFAULT_PORT;

        StorageComputeEngAPI storageAPI = new StorageComputeEngAPIImplementation();
        StorageServiceImpl storageService = new StorageServiceImpl(storageAPI);
        Server server = ServerBuilder.forPort(port).addService(storageService).build().start();

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("Shutting down storage server...");
            server.shutdown();

            try {
                if (!server.awaitTermination(5, TimeUnit.SECONDS)) {
                    server.shutdownNow();
                }
            } catch (InterruptedException exception) {
                server.shutdownNow();
                Thread.currentThread().interrupt();
            }
            storageService.cleanup();
            System.out.println("Storage server has stopped");
        }));

        System.out.println("Storage server listening on port " + port);

        server.awaitTermination();
    }
}
