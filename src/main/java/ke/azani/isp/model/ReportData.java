package ke.azani.isp.model;

import java.util.List;
import java.util.ArrayList;
import java.util.Collections;

/** Read-only tabular data returned by a report query. */
public record ReportData(List<String> columns, List<List<Object>> rows) {
    public ReportData {
        columns = List.copyOf(columns);
        rows = rows.stream()
                .map(row -> Collections.unmodifiableList(new ArrayList<>(row)))
                .toList();
    }
}
