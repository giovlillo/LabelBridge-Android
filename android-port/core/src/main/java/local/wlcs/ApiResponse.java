package local.wlcs;

public final class ApiResponse {
    public final int status;
    public final String contentType, body;
    public ApiResponse(int status, String contentType, String body) {
        this.status = status; this.contentType = contentType; this.body = body;
    }
}
