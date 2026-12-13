package com.example.stafflink;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
public class Issue {
    private final String id;
    private final String title;
    private final String description;
    private final String category;
    private final String createdBy;
    private final String createdByName;
    private final Date createdAt;
    private final String status;
    private final String resolvedBy;
    private final String resolvedByName;
    private final Date resolvedAt;
    private Issue(Builder builder) {
        this.id = builder.id;
        this.title = builder.title;
        this.description = builder.description;
        this.category = builder.category;
        this.createdBy = builder.createdBy;
        this.createdByName = builder.createdByName;
        this.createdAt = builder.createdAt;
        this.status = builder.status;
        this.resolvedBy = builder.resolvedBy;
        this.resolvedByName = builder.resolvedByName;
        this.resolvedAt = builder.resolvedAt;
    }
    public static Issue fromDocument(DocumentSnapshot document) {
        return new Builder()
                .setId(document.getId())
                .setTitle(document.getString("title"))
                .setDescription(document.getString("description"))
                .setCategory(document.getString("category"))
                .setCreatedBy(document.getString("createdBy"))
                .setCreatedByName(document.getString("createdByName"))
                .setCreatedAt(document.getDate("createdAt",
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
                .setStatus(document.getString("status"))
                .setResolvedBy(document.getString("resolvedBy"))
                .setResolvedByName(document.getString("resolvedByName"))
                .setResolvedAt(document.getDate("resolvedAt",
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
                .build();
    }
    public Map<String, Object> toMap() {
        Map<String, Object> issue = new HashMap<>();

        issue.put("title", title);
        issue.put("description", description);
        issue.put("category", category);
        issue.put("createdBy", createdBy);
        issue.put("createdByName", createdByName);
        issue.put("createdAt", FieldValue.serverTimestamp());
        issue.put("status", status);

        return issue;
    }

    public String getId() {
        return id;
    }
    public String getTitle() {
        return title;
    }
    public String getDescription() {
        return description;
    }
    public String getCategory() {
        return category;
    }
    public String getCreatedBy() {
        return createdBy;
    }
    public String getCreatedByName() {
        return createdByName;
    }
    public Date getCreatedAt() {
        return createdAt;
    }
    public String getStatus() {
        return status;
    }
    public String getResolvedBy() { return resolvedBy; }
    public String getResolvedByName() {
        return resolvedByName;
    }
    public Date getResolvedAt() {
        return resolvedAt;
    }
    public boolean isResolved() {
        return "resolved".equals(status);
    }
    public static class Builder {
        private String id;
        private String title;
        private String description;
        private String category;
        private String createdBy;
        private String createdByName;
        private Date createdAt;
        private String status = "open";
        private String resolvedBy;
        private String resolvedByName;
        private Date resolvedAt;

        public Builder setId(String id) {
            this.id = id;
            return this;
        }
        public Builder setTitle(String title) {
            this.title = title;
            return this;
        }
        public Builder setDescription(String description) {
            this.description = description;
            return this;
        }
        public Builder setCategory(String category) {
            this.category = category;
            return this;
        }
        public Builder setCreatedBy(String createdBy) {
            this.createdBy = createdBy;
            return this;
        }
        public Builder setCreatedByName(String createdByName) {
            this.createdByName = createdByName;
            return this;
        }
        public Builder setCreatedAt(Date createdAt) {
            this.createdAt = createdAt;
            return this;
        }
        public Builder setStatus(String status) {
            if ("open".equals(status) || "resolved".equals(status)) {
                this.status = status;
            } else {
                this.status = "open";
            }
            return this;
        }
        public Builder setResolvedBy(String resolvedBy) {
            this.resolvedBy = resolvedBy;
            return this;
        }
        public Builder setResolvedByName(String resolvedByName) {
            this.resolvedByName = resolvedByName;
            return this;
        }
        public Builder setResolvedAt(Date resolvedAt) {
            this.resolvedAt = resolvedAt;
            return this;
        }
        public Issue build() {
            if (title == null || title.trim().isEmpty()) {
                throw new IllegalArgumentException("Title is required");
            }
            if (description == null || description.trim().isEmpty()) {
                throw new IllegalArgumentException("Description is required");
            }
            if (category == null || category.trim().isEmpty()) {
                throw new IllegalArgumentException("Category is required");
            }
            return new Issue(this);
        }
    }
}