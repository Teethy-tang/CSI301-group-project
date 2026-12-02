package edu.xjtlu.csi301.fogmap.data.model;

import java.util.*;

/** Versioned content DTOs. IDs and one-based PDF pages are preserved from the bundle. */
public final class CourseData {
    public static class Source {
        public String materialId, printedPageLabel, url, sourceText, note;
        public Integer pageNumber;
    }
    public static class Info {
        public String value, verificationStatus, note, kind;
        public List<Source> sources = new ArrayList<>();
    }
    public static class Staff extends Info {
        public Info officeHour, office;
    }
    public static class Course {
        public String id, code, name, courseVersionId, description, academicYear, semester, zoneId, datasetKind;
        public boolean scheduleEnabled;
        public List<Staff> staff = new ArrayList<>();
        public List<Info> teachingInfo = new ArrayList<>();
        public List<Source> sources = new ArrayList<>();
        public List<String> overviewNodeIds = new ArrayList<>();
    }
    public static class Lecture {
        public String id, courseId, courseVersionId, title, summary, verificationStatus;
        public int lectureNumber, displayOrder;
        public String lectureSuffix;

        public String numberLabel() {
            return lectureNumber + (lectureSuffix == null ? "" : lectureSuffix);
        }

        public String badgeLabel() {
            return String.format(Locale.ROOT, "L%02d%s", lectureNumber,
                    lectureSuffix == null ? "" : lectureSuffix);
        }
        public Integer teachingWeek;
        public List<String> materialIds = new ArrayList<>();
        public List<Source> sources = new ArrayList<>();
    }
    public static class Node {
        public String id, courseId, courseVersionId, lectureId, title, summary, explanation, verificationStatus;
        public List<String> aliases = new ArrayList<>(), keywords = new ArrayList<>(), examples = new ArrayList<>();
        public List<Source> sources = new ArrayList<>();
        public int displayOrder;
    }
    public static class Edge {
        public String id, courseVersionId, fromNodeId, toNodeId, type, reason, verificationStatus;
        public List<Source> sources = new ArrayList<>();
    }
    public static class Material {
        public String id, courseId, courseVersionId, kind, title, sourceFile, pdfPath, sha256, sourceDate, verificationStatus;
        public int pageCount, revision;
    }
    public static class Event {
        public String id, courseId, courseVersionId, title, type, startAt, endAt, dateOnly, zoneId, timeStatus, location, scopeStatus, sourceStatus, datasetKind, updatedAt;
        public int sourceRevision;
        public List<String> scopeLectureIds = new ArrayList<>(), scopeNodeIds = new ArrayList<>();
        public List<Source> sourceRefs = new ArrayList<>();
    }
    public static class Manifest {
        public int schemaVersion, datasetVersion;
        public String courseId, courseVersionId, datasetKind, academicYear, semester, updatedAt;
        public List<String> files;
        public Coverage coverage;
    }
    public static class Coverage {
        public List<String> lectureIds;
        public int nodeCount;
        public String description;
        public boolean isCompleteCourse;
    }
    public String assetBase;
    public Manifest manifest;
    public Course course;
    public List<Lecture> lectures = new ArrayList<>();
    public List<Node> nodes = new ArrayList<>();
    public List<Edge> edges = new ArrayList<>();
    public List<Material> materials = new ArrayList<>();
    public List<Event> events = new ArrayList<>();
    public Node node(String id) { return nodes.stream().filter(n -> n.id.equals(id)).findFirst().orElse(null); }
    public Lecture lecture(String id) { return lectures.stream().filter(n -> n.id.equals(id)).findFirst().orElse(null); }
    public Material material(String id) { return materials.stream().filter(n -> n.id.equals(id)).findFirst().orElse(null); }
}
