package cn.valolineup.common.web;

import org.slf4j.MDC;

public final class TraceIds {

    public static final String HEADER = "X-Trace-Id";
    public static final String KEY = "traceId";

    private TraceIds() {
    }

    public static String current() {
        String id = MDC.get(KEY);
        return id == null ? "" : id;
    }
}
