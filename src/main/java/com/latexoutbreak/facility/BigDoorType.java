package com.latexoutbreak.facility;

/**
 * The big multi-block doors. Each is {@code width} x {@code height} blocks; the panel sits between {@code z0} and
 * {@code z1} (in pixels, for a door facing north) and takes {@code duration} ticks to open.
 */
public enum BigDoorType {
    /** 2x2: two wide panels slide apart into the walls. */
    DOUBLE("large_lab_door", "large_security_door", 2, 2, 12, 7, 9, 60),
    /** 2x2: the locking wheel spins, steam vents, and the heavy hatch swings open on its hinge. */
    BULKHEAD("bulkhead_door", "secure_bulkhead_door", 2, 2, 44, 5, 11, 100),
    /** 3x3: grinds up into the ceiling behind flashing warning lights. */
    BLAST("blast_door", "secure_blast_door", 3, 3, 56, 5, 11, 140),
    /** 4x3: rolls up into its housing slat by slat. */
    SHUTTER("shutter_door", "secure_shutter_door", 4, 3, 40, 7, 9, 100),
    /** 3x3: eight blades spiral back into the frame like a camera shutter. */
    IRIS("iris_door", "secure_iris_door", 3, 3, 40, 5, 11, 100),
    /** 2x2: four panels with interlocking teeth split apart diagonally, up, down and sideways at once. */
    JAW("jaw_door", "secure_jaw_door", 2, 2, 40, 6, 10, 80),
    /** 3x3: the handle spins, eight bolts pull back, the round door pushes out on its arm and swings aside. */
    VAULT("vault_door", "secure_vault_door", 3, 3, 130, 3, 13, 160),
    /** 2x2: a barred glass panel that the hydraulic pistons lift up into the ceiling. */
    CELL("containment_cell_door", "secure_containment_cell_door", 2, 2, 50, 6, 10, 80),
    /** 2x2: a heavy sealed panel that works in pairs: only one door of a pair opens at a time, with a decon cycle between. */
    AIRLOCK("airlock_door", "secure_airlock_door", 2, 2, 50, 5, 11, 80),
    /** 2x2: two-speed doors that part from the middle with a chime, under a floor display. Close again by themselves. */
    ELEVATOR("elevator_door", null, 2, 2, 30, 6, 10, 100);

    public final String id;
    public final String secureId;
    public final int width;
    public final int minWidth;
    public final int height;
    public final int duration;
    public final float z0;
    public final float z1;
    public final int autoClose;

    BigDoorType(String id, String secureId, int width, int height, int duration, float z0, float z1, int autoClose) {
        this.id = id;
        this.secureId = secureId;
        this.width = width;
        this.minWidth = id.equals("shutter_door") ? 2 : width;
        this.height = height;
        this.duration = duration;
        this.z0 = z0;
        this.z1 = z1;
        this.autoClose = autoClose;
    }

    public String id(boolean secure) { return secure ? secureId : id; }

    public boolean hasSecure() { return secureId != null; }

    /** Doors that close again by themselves after {@code autoClose} ticks even without a keycard. */
    public boolean selfClosing() { return this == ELEVATOR; }
}
