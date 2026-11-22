package datastore;

import project.annotations.ProcessAPI;
import compute.eng.ComputationResult;

@ProcessAPI
public interface StorageComputeEngAPI {
    IntData read(StoreRequest storeRequest, String delimiter);

    boolean write(StoreRequest storeRequest, String delimiter, ComputationResult result);
}
