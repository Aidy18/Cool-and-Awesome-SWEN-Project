package network;

import compute.eng.ComputationAPI;
import compute.eng.ComputationAPIImplementation;
import datastore.StorageComputeGrpcAPI;
import user.UserComputeEngAPI;
import user.WorkHandler;

public class ServerMain {
    private static final String STORAGE_HOST = "localhost";
    private static final int STORAGE_PORT = 50052;

    private ServerMain() {
    }

    public static void main(String[] args) throws Exception {

        int computePort = args.length > 0
                ? Integer.parseInt(args[0])
                : GrpcServer.DEFAULT_PORT;

        String storageHost = args.length > 1
                ? args[1]
                : STORAGE_HOST;

        int storagePort = args.length > 2
                ? Integer.parseInt(args[2])
                : STORAGE_PORT;

        // Connect to the separate storage process.
        try (StorageComputeGrpcAPI storageAPI =
                new StorageComputeGrpcAPI(
                        storageHost, storagePort)) {

           ComputationAPI computeAPI = new ComputationAPIImplementation(storageAPI);
           UserComputeEngAPI userComputeAPI = new WorkHandler(storageAPI, computeAPI);

            GrpcServer server = new GrpcServer(computePort, userComputeAPI).start();

            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                try {
                    server.shutdown();
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                }
            }));

            System.out.println(
                    "Compute server listening on port "
                            + server.getPort());

            System.out.println(
                    "Connected to storage server at "
                            + storageHost + ":" + storagePort);

            server.awaitTermination();
        }
    }
}
