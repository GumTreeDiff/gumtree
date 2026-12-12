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

package com.github.gumtreediff.client;

import com.github.gumtreediff.utils.Registry;

import java.util.ArrayList;
import java.util.List;

public class Clients extends Registry<String, Client, Register> {
    private static Clients registry;

    public static synchronized Clients getInstance() {
        if (registry == null) {
            registry = new Clients();
            registry.discoverEntries();
        }
        return registry;
    }

    /**
     * Discovers and installs clients available on the classpath.
     */
    public synchronized void discoverEntries() {
        installAnnotatedSubclasses(Client.class, Register.class);
    }

    /**
     * Returns the clients, in the order of their priority.
     *
     * @return the client entries
     */
    public List<ClientEntry> getClientEntries() {
        List<ClientEntry> clients = new ArrayList<>();
        for (Entry entry : getEntries())
            clients.add((ClientEntry) entry);
        return clients;
    }

    @Override
    protected Entry newEntry(Class<? extends Client> clazz, Register annotation) {
        String name = annotation.name().equals(Register.no_value)
                ? clazz.getSimpleName() : annotation.name();
        return new ClientEntry(name.toLowerCase(), clazz, annotation);
    }

    /**
     * A registered client: its command name, description and how to create it.
     */
    public class ClientEntry extends Entry {
        /** The description of the client, shown in the help. */
        public final String description;
        private final Factory<? extends Client> clientFactory;

        ClientEntry(String id, Class<? extends Client> clazz, Register annotation) {
            this(id, clazz, annotation, defaultFactory(clazz));
        }

        private ClientEntry(String id, Class<? extends Client> clazz, Register annotation,
                            Factory<? extends Client> factory) {
            super(id, clazz, factory, annotation.priority());
            this.description = annotation.description();
            this.clientFactory = factory;
        }

        /**
         * Creates a new instance of the client, whose options are not parsed yet.
         *
         * @return the new client
         * @throws ReflectiveOperationException if the client cannot be instantiated
         */
        public Client newClient() throws ReflectiveOperationException {
            return clientFactory.newInstance(new Object[0]);
        }

        @Override
        protected boolean handle(String key) {
            return id.equalsIgnoreCase(key);
        }

        @Override
        public String toString() {
            return String.format("%s: %s", id, description);
        }
    }
}
