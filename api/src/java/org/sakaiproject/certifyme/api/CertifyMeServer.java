package org.sakaiproject.certifyme.api;

/**
 * CertifyMe's regional servers - single source of truth, mirroring
 * {@code servers.py} in the Open edX plugin. The APAC endpoint is confirmed
 * live-working; the others follow the same confirmed URL pattern
 * (CertifyMe's own Moodle plugin lists all four) but have not individually
 * been live-tested.
 */
public enum CertifyMeServer {

    APAC("apac", "APAC (https://apac.platform.certifyme.dev)", "https://apac.platform.certifyme.dev/api/v2/credential"),
    EU2("eu2", "EU2 (https://eu2.certifyme.org)", "https://eu2.certifyme.org/api/v2/credential"),
    US1("us1", "US1 (https://us1.certifyme.org)", "https://us1.certifyme.org/api/v2/credential"),
    BUTTERFLY("butterfly", "Butterfly (https://butterfly.certifyme.org)", "https://butterfly.certifyme.org/api/v2/credential");

    private final String key;
    private final String label;
    private final String endpoint;

    CertifyMeServer(String key, String label, String endpoint) {
        this.key = key;
        this.label = label;
        this.endpoint = endpoint;
    }

    public String getKey() {
        return key;
    }

    public String getLabel() {
        return label;
    }

    public String getEndpoint() {
        return endpoint;
    }

    public static CertifyMeServer fromKey(String key) {
        for (CertifyMeServer server : values()) {
            if (server.key.equals(key)) {
                return server;
            }
        }
        return APAC;
    }
}
