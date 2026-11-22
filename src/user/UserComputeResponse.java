package user;

import java.util.List;

public class UserComputeResponse {
    private final List<Integer> results;
    private String message;
    private final boolean success;

    public UserComputeResponse(List<Integer> results, String message) {
        this.results = results;
        this.message = message;
        this.success = true;
    }

    // Failed computation
    public UserComputeResponse(String message) {
        this.results = null;
        this.message = message;
        this.success = false;
    }
    
    public Integer getGPF() {
        if(!success || results == null || results.isEmpty()) {
            return null;
        }
        return results.get(results.size() -1);
    }

    public List<Integer> getResults() {
        return results;
    }

    public String getMessage() {
        return message;
    }
    
    public void setMessage(String msg) {
        this.message = msg;
    }

    public boolean isSuccess() {
        return success;
    }
}
