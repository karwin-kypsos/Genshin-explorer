package app.trail.explorer;

import java.util.Locale;

final class ImportStatus {
    // Never display downloader output. It can include signed media URLs.
    static String explain(String detail) {
        String s=String.valueOf(detail).toLowerCase(Locale.ROOT);
        if(s.contains("no space")||s.contains("650 mib"))
            return "STORAGE · Free at least 650 MiB, then retry.";
        if(s.contains("sign in")||s.contains("private video")||s.contains("members-only"))
            return "ACCESS · This video needs verification or permission. Choose a public guide or a local clip.";
        if(s.contains("403")||s.contains("429")||s.contains("forbidden"))
            return "REFUSED · YouTube refused the request. Try later or choose a local clip.";
        if(s.contains("video unavailable")||s.contains("not available in your country"))
            return "UNAVAILABLE · Check whether this guide plays in YouTube.";
        if(s.contains("timed out")||s.contains("network is unreachable")||s.contains("resolve")||
           s.contains("name resolution")||s.contains("certificate_verify_failed")||s.contains("getaddrinfo"))
            return "NETWORK · Check internet access and automatic date and time, then retry.";
        if(s.contains("does not pass filter")||s.contains("does not match filter"))
            return "DURATION · Choose a recorded guide up to four hours long.";
        if(s.contains("larger than")||s.contains("max-filesize")||s.contains("too large"))
            return "SIZE · Choose a shorter guide. The limit is 384 MiB.";
        if(s.contains("no module named")||s.contains("cannot run program")||s.contains("python error"))
            return "RUNTIME · The importer could not run on this device. Try a local clip.";
        if(s.contains("format")||s.contains("no video"))
            return "FORMAT · No usable silent MP4 was found within the limits. Try a shorter guide or local clip.";
        return "IMPORT · The downloader returned no usable video. Retry or choose a local clip.";
    }
}
