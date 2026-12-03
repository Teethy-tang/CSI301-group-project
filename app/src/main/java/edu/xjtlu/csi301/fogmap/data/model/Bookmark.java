package edu.xjtlu.csi301.fogmap.data.model;

public record Bookmark(String targetType, String targetId, String courseVersionId, String title,
                       String authorName, int revision) {
    public boolean sharedPost() {
        return targetType == null || "post".equals(targetType);
    }
}
