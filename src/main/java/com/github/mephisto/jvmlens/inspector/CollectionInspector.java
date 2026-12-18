package com.github.mephisto.jvmlens.inspector;

import com.sun.jdi.ObjectReference;

import java.util.function.BooleanSupplier;

public interface CollectionInspector {
    boolean supports(String runtimeType);

    CollectionSnapshot inspect(ObjectReference collection, BooleanSupplier cancelled);
}
