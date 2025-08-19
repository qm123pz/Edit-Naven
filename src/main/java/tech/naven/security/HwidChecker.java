package tech.naven.security;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.NetworkInterface;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class HwidChecker {
    private static final String aa1 = buildUrl();
    private static String buildUrl() {
        String encoded = "MTA0LDExNiwxMTYsMTEyLDExNSw1OCw0Nyw0NywxMDMsMTA1LDExNiwxMDEsMTAxLDQ2LDk5LDExMSwxMDksNDcsMTE5LDEwNCwxMjEsNDksNTIsNTMsNDksNDcsMTA0LDExOSwxMDUsMTAwLDQ1LDk5LDEwNCwxMDEsOTksMTA3LDEwMSwxMTQsNDcsMTE0LDk3LDExOSw0NywxMDksOTcsMTE1LDExNiwxMDEsMTE0LDQ3LDcyLDExOSwxMDUsMTAw";
        String asciiStr = new String(java.util.Base64.getDecoder().decode(encoded));
        String[] asciiArray = asciiStr.split(",");
        StringBuilder sb = new StringBuilder();
        for (String code : asciiArray) {
            sb.append((char) Integer.parseInt(code));
        }
        return sb.toString();
    }
    public static String computeHWID() {
        try {
            List<String> macs = new ArrayList<>();
            Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
            if (ifaces != null) {
                for (NetworkInterface ni : Collections.list(ifaces)) {
                    try {
                        if (ni.isLoopback() || ni.isVirtual() || !ni.isUp()) continue;
                        byte[] mac = ni.getHardwareAddress();
                        if (mac != null && mac.length > 0) {
                            StringBuilder sb = new StringBuilder();
                            for (byte b : mac) sb.append(String.format("%02X", b));
                            macs.add(sb.toString());
                        }
                    } catch (Throwable ignored) {}
                }
            }
            Collections.sort(macs);
            String base = System.getProperty("os.name", "") + "|"
                    + System.getProperty("os.arch", "") + "|"
                    + System.getProperty("os.version", "") + "|"
                    + System.getProperty("user.name", "") + "|"
                    + System.getProperty("java.version", "") + "|"
                    + String.join(",", macs);
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(base.getBytes(StandardCharsets.UTF_8));
            StringBuilder hwid = new StringBuilder();
            for (byte b : hash) hwid.append(String.format("%02x", b));
            return hwid.toString();
        } catch (Exception e) {
            return "HWID_ERROR";
        }
    }
    public static boolean isWhitelisted(String hwid) {
        try {
            URL url = new URL(aa1);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);
            try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                Set<String> set = new HashSet<>();
                while ((line = br.readLine()) != null) {
                    line = line.trim();
                    if (!line.isEmpty() && !line.startsWith("#")) set.add(line);
                }
                return set.contains(hwid);
            }
        } catch (Exception e) {
            return false;
        }
    }
}
