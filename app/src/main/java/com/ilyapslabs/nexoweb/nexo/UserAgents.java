/* Copyright © 2026 Ilya-PS Labs. All rights reserved. */
package com.ilyapslabs.nexoweb.nexo;

/** The user agent list, in the order of R.array.nx_user_agents. */
public final class UserAgents {
    public static final String CUSTOM = "agent_custom";

    private static final String PRE = "Mozilla/5.0 (";
    private static final String WEBKIT = ") AppleWebKit/537.36 (KHTML, like Gecko) Chrome/{v}.0.0.0 ";
    private static final String APPLE = ") AppleWebKit/605.1.15 (KHTML, like Gecko) ";

    /** Same order as R.array.nx_user_agents; "" keeps the engine default. {v} = engine major version. */
    public static final String[] STRINGS = {
            "",
            PRE + "Linux; Android 16; Mobile" + WEBKIT + "Mobile Safari/537.36",
            PRE + "Linux; Android 10; K" + WEBKIT + "Mobile Safari/537.36",
            PRE + "Windows NT 10.0; Win64; x64" + WEBKIT + "Safari/537.36",
            PRE + "Windows NT 10.0; Win64; x64" + WEBKIT + "Safari/537.36 Edg/{v}.0.0.0",
            PRE + "Macintosh; Intel Mac OS X 10_15_7" + APPLE + "Version/27.0 Safari/605.1.15",
            PRE + "iPhone; CPU iPhone OS 18_7 like Mac OS X" + APPLE + "Version/27.0 Mobile/15E148 Safari/604.1",
            PRE + "iPad; CPU OS 18_7 like Mac OS X" + APPLE + "Version/27.0 Mobile/15E148 Safari/604.1",
            PRE + "X11; Linux x86_64" + WEBKIT + "Safari/537.36"};

    private UserAgents() {}

    /** Major Chrome version inside a user agent string, or the fallback. */
    public static String version(String agent, String fallback) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("Chrome/(\\d+)").matcher(agent == null ? "" : agent);
        return m.find() ? m.group(1) : fallback;
    }

    public static String fill(int index, String version) {
        return STRINGS[index].replace("{v}", version);
    }
}
