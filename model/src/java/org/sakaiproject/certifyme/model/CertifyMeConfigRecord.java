package org.sakaiproject.certifyme.model;

import java.util.Date;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Persistent form of {@link org.sakaiproject.certifyme.api.CertifyMeConfig}.
 *
 * Kept as a single mutable row (one config for the whole Sakai instance),
 * unlike Open edX's versioned {@code ConfigurationModel} history - a
 * reasonable simplification for the first version of this tool, not a
 * deliberate architectural choice to avoid revisiting later.
 */
@Data
@EqualsAndHashCode(of = "id")
public class CertifyMeConfigRecord {

    private String id;
    private boolean enabled;
    private String server;
    private String apiToken;
    private String templateId;
    private String text;
    private String verifyMode;
    private String verifyCode;
    private String licenseNumber;
    private String customFields;
    private boolean autoIssueCertificates;
    private int apiTimeoutSeconds;
    private int apiMaxRetries;
    private double passingScore;
    private Date modified;
    private String modifiedByUserId;
}
