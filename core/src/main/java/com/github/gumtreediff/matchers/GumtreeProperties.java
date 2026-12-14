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
 * along with GumTree.  If not, see <http://www.gnu.org/licenses/>.
 *
 * Copyright 2011-2015 Jean-Rémy Falleri <jr.falleri@gmail.com>
 * Copyright 2011-2015 Floréal Morandat <florealm@gmail.com>
 */
package com.github.gumtreediff.matchers;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

public class GumtreeProperties {
    Map<String, Object> properties = new HashMap<>();

    public void put(ConfigurationOptions option, Object value) {
        if (option != null)
            this.properties.put(option.name(), value);
    }

    public Object get(ConfigurationOptions option) {
        if (option != null)
            return this.properties.get(option.name());
        else
            return null;
    }

    /**
     * The value set for a property, or null when none is set. It only reads: a matcher's defaults
     * never end up in the properties, so the same properties can configure several matchers.
     *
     * @param propertyName name of the property
     */
    private Object valueOf(String propertyName) {
        return properties.get(propertyName);
    }

    /**
     * The value set for a property, or the given default when none is set. The default is not
     * stored: otherwise, a matcher configured later with the same properties would take the
     * defaults of this one for values set by the user.
     */
    public String tryConfigure(ConfigurationOptions propertyName, String value) {
        return tryConfigure(propertyName.name(), value);
    }

    private String tryConfigure(String propertyName, String value) {
        Object property = valueOf(propertyName);
        if (property != null)
            return property.toString();

        return value;
    }

    /** The value set for a property, or the given default, not stored, when none is set. */
    public int tryConfigure(ConfigurationOptions propertyName, int value) {
        return tryConfigure(propertyName.name(), value);
    }

    private int tryConfigure(String propertyName, int value) {
        Object property = valueOf(propertyName);
        if (property != null) {
            try {
                return Integer.parseInt(property.toString());
            }
            catch (Exception e) {
                throw new IllegalArgumentException(e);
            }
        }
        return value;
    }

    /** The value set for a property, or the given default, not stored, when none is set. */
    public double tryConfigure(ConfigurationOptions propertyName, double value) {
        return tryConfigure(propertyName.name(), value);
    }

    /** The value set for a property, or the given default, not stored, when none is set. */
    public double tryConfigure(String propertyName, double value) {
        Object property = valueOf(propertyName);
        if (property != null) {
            try {
                return Double.parseDouble(property.toString());
            }
            catch (Exception e) {
                throw new IllegalArgumentException(e);
            }
        }
        return value;
    }

    public String toString() {
        return properties.keySet().stream()
                .map(key -> key + "=" + properties.get(key))
                .collect(Collectors.joining(", ", "{", "}"));
    }
}
