package com.alankontrol.models;

/** Tek bir alanın bir eylem hakkındaki kararı. */
public enum Karar {
    IZIN,
    RET,
    /** Alanın bu konuda kuralı yok; daha düşük öncelikli alana / global varsayılana bakılır. */
    YOK
}
