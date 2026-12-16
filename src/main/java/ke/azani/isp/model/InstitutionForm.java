package ke.azani.isp.model;

public record InstitutionForm(
        String name,
        String category,
        String contactName,
        String phone,
        String email,
        int users,
        int computersRequired,
        int computersAvailable,
        int lanNodesRequired,
        int lanNodesAvailable,
        int bandwidthMbps) {
}
