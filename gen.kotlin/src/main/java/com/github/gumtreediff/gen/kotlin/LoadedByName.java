/*
 * This file is part of GumTree.
 *
 * GumTree is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * GumTree is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with GumTree. If not, see <http://www.gnu.org/licenses/>.
 *
 * Copyright 2026 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */
package com.github.gumtreediff.gen.kotlin;

import org.jetbrains.kotlin.psi.impl.KotlinElementTypeProviderImpl;

/**
 * The classes that the Kotlin compiler only loads by their name. The distribution leaves out the classes that
 * nothing refers to (see minimize in dist/build.gradle), so it needs these references to keep them.
 */
final class LoadedByName {
    static final Class<?>[] CLASSES = {KotlinElementTypeProviderImpl.class};

    private LoadedByName() {
    }
}
