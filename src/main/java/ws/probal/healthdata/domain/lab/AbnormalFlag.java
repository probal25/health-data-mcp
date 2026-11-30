package ws.probal.healthdata.domain.lab;

/** The flag as the laboratory reported it. No flag means "not assessed", never "normal". */
public enum AbnormalFlag {
    /** Normal. */
    N,
    /** Low. */
    L,
    /** High. */
    H,
    /** Critically low. */
    LL,
    /** Critically high. */
    HH,
    /** Abnormal, for a textual result. */
    A
}
