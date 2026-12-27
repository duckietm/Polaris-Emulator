package polaris.plugin;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.net.URLClassLoader;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.core.ConfigurationManager;
import polaris.core.Easter;
import polaris.hotel.commands.CommandHandler;
import polaris.hotel.games.freeze.FreezeGame;
import polaris.hotel.games.tag.TagGame;
import polaris.hotel.items.interactions.games.football.InteractionFootballGate;
import polaris.hotel.users.RoomLookOverride;
import polaris.hotel.wired.core.WiredManager;
import polaris.hotel.wired.highscores.WiredHighscoreManager;
import polaris.messages.PacketManager;
import polaris.messages.RuntimeValidationReport;
import polaris.plugin.events.emulator.EmulatorConfigUpdatedEvent;
import polaris.plugin.events.emulator.EmulatorLoadedEvent;
import polaris.plugin.events.roomunit.RoomUnitLookAtPointEvent;
import polaris.plugin.events.users.UserDisconnectEvent;
import polaris.plugin.events.users.UserExitRoomEvent;
import polaris.plugin.events.users.UserSavedLookEvent;
import polaris.plugin.events.users.UserSavedMottoEvent;
import polaris.plugin.events.users.UserTakeStepEvent;
import polaris.plugin.remap.LegacyNames;
import polaris.plugin.remap.RemappingPluginClassLoader;
import polaris.threading.runnables.RoomTrashing;

public class PluginManager {

    private static final Logger LOGGER = LoggerFactory.getLogger(PluginManager.class);

    // Gson is thread-safe and immutable once built — reuse one instance instead
    // of building a parser per plugin-config load.
    private static final Gson PLUGIN_GSON = new GsonBuilder().create();

    // Walked by every denied permission check on the network threads while a reload clears and refills it.
    private final Set<PolarisPlugin> plugins = ConcurrentHashMap.newKeySet();
    // Rebuilt by every load, so the client sees the scripts of the plugins loaded now.
    private volatile PluginClientScripts clientScripts = PluginClientScripts.EMPTY;
    private final Set<Method> methods = new HashSet<>();
    private final BooleanSupplier honorPriority;
    private final Object dispatchStateLock = new Object();
    private volatile DispatchSnapshot dispatchSnapshot = DispatchSnapshot.empty();
    private volatile boolean reloading;
    /** Told the class loader of every plugin being unloaded, so what it registered elsewhere leaves with it. */
    private final List<Consumer<ClassLoader>> unloadHooks = new CopyOnWriteArrayList<>();

    public PluginManager() {
        this(() -> false);
    }

    public PluginManager(ConfigurationManager configuration) {
        this(prioritySetting(configuration));
    }

    PluginManager(BooleanSupplier honorPriority) {
        this.honorPriority = Objects.requireNonNull(honorPriority);
    }

    private static BooleanSupplier prioritySetting(ConfigurationManager configuration) {
        ConfigurationManager requiredConfiguration = Objects.requireNonNull(configuration);
        return () -> requiredConfiguration.getBoolean("polaris.events.honor_priority", false);
    }

    @EventHandler
    public static void globalOnConfigurationUpdated(EmulatorConfigUpdatedEvent event) {
        var configuration = Emulator.getConfig();
        boolean runtimeReady = Emulator.isReady;
        new RoomConfigurationBinder(configuration, PluginManager::parsePaydayTimestamp).bind();
        new WiredConfigurationBinder(configuration).bind();
        new NetworkConfigurationBinder(configuration).bind();
        new CatalogConfigurationBinder(configuration, runtimeReady).bind();
        new CameraConfigurationBinder(configuration).bind();

        if (runtimeReady) {
            Emulator.getGameEnvironment().getCreditsScheduler().reloadConfig();
            Emulator.getGameEnvironment().getPointsScheduler().reloadConfig();
            Emulator.getGameEnvironment().getPixelScheduler().reloadConfig();
            Emulator.getGameEnvironment().getGotwPointsScheduler().reloadConfig();
            Emulator.getGameEnvironment().subscriptionScheduler.reloadConfig();
        }
    }

    static long parsePaydayTimestamp(String value) {
        ParsePosition position = new ParsePosition(0);
        Date parsed = value == null ? null : new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").parse(value, position);
        if (parsed == null) {
            LOGGER.warn(
                    "Invalid subscriptions.hc.payday.next_date '{}' "
                            + "(expected yyyy-MM-dd HH:mm:ss); "
                            + "HC payday is paused until it is corrected.",
                    value);
            return Integer.MAX_VALUE;
        }
        long timestamp = parsed.getTime() / 1000L;
        if (timestamp > Integer.MAX_VALUE) {
            return Integer.MAX_VALUE;
        }
        if (timestamp < Integer.MIN_VALUE) {
            return Integer.MIN_VALUE;
        }
        return timestamp;
    }

    public void loadPlugins() {
        synchronized (this.dispatchStateLock) {
            this.reloading = true;
            try {
                this.loadPluginsInternal();
            } finally {
                try {
                    this.publishDispatchSnapshot();
                } finally {
                    this.reloading = false;
                }
            }
        }
    }

    private void loadPluginsInternal() {
        this.disposePluginsInternal();

        File loc = new File("plugins");

        if (!loc.exists()) {
            if (loc.mkdirs()) {
                LOGGER.info("Created plugins directory!");
            }
        }

        for (File file : Objects.requireNonNull(
                loc.listFiles(file -> file.getPath().toLowerCase().endsWith(".jar")))) {
            URLClassLoader urlClassLoader = null;
            InputStream stream = null;
            boolean retainPluginResources = false;

            try {
                // Plugins compiled against the old emulator names are rewritten as they load.
                urlClassLoader = new RemappingPluginClassLoader(
                        file.toURI().toURL(), PluginManager.class.getClassLoader(), LegacyNames.standard());
                stream = urlClassLoader.getResourceAsStream("plugin.json");

                if (stream == null) {
                    throw new RuntimeException("Invalid Jar! Missing plugin.json in: " + file.getName());
                }

                // available() is only an estimate and one read() may return part of the file: read it whole, with a
                // limit, so a large or slow plugin.json is neither cut short nor read without bound.
                byte[] content = stream.readNBytes(MAX_PLUGIN_JSON_BYTES + 1);
                if (content.length > MAX_PLUGIN_JSON_BYTES) {
                    throw new RuntimeException(
                            "plugin.json is larger than " + MAX_PLUGIN_JSON_BYTES + " bytes in: " + file.getName());
                }

                if (content.length > 0) {
                    String body = new String(content, java.nio.charset.StandardCharsets.UTF_8);

                    PluginConfiguration pluginConfigurtion = PLUGIN_GSON.fromJson(body, PluginConfiguration.class);
                    RuntimeValidationReport validationReport = PluginRuntimeValidator.validatePluginClass(
                            file.getName(), pluginConfigurtion, urlClassLoader);

                    if (validationReport.hasErrors()) {
                        validationReport.logErrors(LOGGER, "Plugin validation");
                        continue;
                    }

                    try {
                        Class<?> clazz = urlClassLoader.loadClass(pluginConfigurtion.main);
                        Class<? extends PolarisPlugin> stackClazz = clazz.asSubclass(PolarisPlugin.class);
                        Constructor<? extends PolarisPlugin> constructor = stackClazz.getConstructor();
                        PolarisPlugin plugin = constructor.newInstance();
                        plugin.configuration = pluginConfigurtion;
                        plugin.classLoader = urlClassLoader;
                        plugin.stream = stream;
                        // Registered only once it started: a plugin whose onEnable threw stayed listed half
                        // set up, its handlers and permission checks live.
                        plugin.onEnable();
                        this.plugins.add(plugin);
                        retainPluginResources = true;
                    } catch (Exception e) {
                        CommandHandler.removeCommandsLoadedBy(urlClassLoader);
                        LOGGER.error("Could not load plugin {}!", pluginConfigurtion.name);
                        LOGGER.error("Caught exception", e);
                    }
                }
            } catch (Exception e) {
                LOGGER.error("Caught exception", e);
            } finally {
                if (!retainPluginResources) {
                    closeRejectedPluginResources(stream, urlClassLoader, file.getName());
                }
            }
        }

        this.clientScripts = PluginClientScripts.collect(this.plugins);
    }

    private static void closeQuietly(Closeable resource, String pluginName) {
        if (resource == null) return;

        try {
            resource.close();
        } catch (IOException e) {
            LOGGER.error("Failed to release a resource of plugin {}", pluginName, e);
        }
    }

    private static void closeRejectedPluginResources(InputStream stream, URLClassLoader classLoader, String jarName) {
        if (stream != null) {
            try {
                stream.close();
            } catch (IOException e) {
                LOGGER.warn("Failed to close plugin.json stream for rejected plugin {}.", jarName, e);
            }
        }

        if (classLoader != null) {
            try {
                classLoader.close();
            } catch (IOException e) {
                LOGGER.warn("Failed to close classloader for rejected plugin {}.", jarName, e);
            }
        }
    }

    /** The largest plugin.json a plugin may ship. */
    static final int MAX_PLUGIN_JSON_BYTES = 64 * 1024;

    // The object a plugin's handler is called on, when the listener is not the plugin itself. Only the methods were
    // kept, so a handler of a separate listener object was called on the plugin and always failed.
    private final Map<Method, Object> listenerReceivers = new ConcurrentHashMap<>();

    public void registerEvents(PolarisPlugin plugin, EventListener listener) {
        synchronized (this.dispatchStateLock) {
            synchronized (plugin.registeredEvents) {
                Method[] methods = listener.getClass().getMethods();

                for (Method method : methods) {
                    if (method.getAnnotation(EventHandler.class) != null) {
                        if (method.getParameterTypes().length == 1) {
                            if (Event.class.isAssignableFrom(method.getParameterTypes()[0])) {
                                final Class<?> eventClass = method.getParameterTypes()[0];

                                if (!plugin.registeredEvents.containsKey(eventClass.asSubclass(Event.class))) {
                                    plugin.registeredEvents.put(eventClass.asSubclass(Event.class), new HashSet<>());
                                }

                                plugin.registeredEvents
                                        .get(eventClass.asSubclass(Event.class))
                                        .add(method);

                                if (listener != plugin) {
                                    this.listenerReceivers.put(method, listener);
                                } else {
                                    this.listenerReceivers.remove(method);
                                }
                            }
                        }
                    }
                }
            }

            if (!this.reloading) {
                this.publishDispatchSnapshot();
            }
        }
    }

    public <T extends Event> T fireEvent(T event) {
        Class<? extends Event> eventType = event.getClass().asSubclass(Event.class);
        DispatchSnapshot snapshot = this.currentDispatchSnapshot(eventType);
        boolean corrected = this.honorPriority.getAsBoolean();
        List<HandlerInvocation> handlers = snapshot.handlersFor(event, corrected);

        for (HandlerInvocation handler : handlers) {
            if (corrected && event.isCancelled() && handler.ignoresCancelled()) {
                continue;
            }
            handler.invoke(event);
        }

        return event;
    }

    public boolean isRegistered(Class<? extends Event> clazz, boolean pluginsOnly) {
        DispatchSnapshot snapshot = this.currentDispatchSnapshot(clazz);
        if (snapshot.hasPluginHandler(clazz)) {
            return true;
        }

        return !pluginsOnly && snapshot.hasDefaultHandler(clazz);
    }

    public void dispose() {
        synchronized (this.dispatchStateLock) {
            this.reloading = true;
            try {
                this.disposePluginsInternal();
            } finally {
                try {
                    this.publishDispatchSnapshot();
                } finally {
                    this.reloading = false;
                }
            }
        }

        LOGGER.info("Disposed Plugin Manager!");
    }

    /**
     * Runs {@code hook} with the class loader of each plugin being unloaded, before the loader is closed. The packet
     * manager uses it to drop the plugin's handlers and callables.
     */
    public void onPluginUnload(Consumer<ClassLoader> hook) {
        this.unloadHooks.add(Objects.requireNonNull(hook));
    }

    private void disposePluginsInternal() {
        this.clientScripts = PluginClientScripts.EMPTY;
        for (PolarisPlugin p : this.plugins) {
            if (p != null) {

                try {
                    p.onDisable();
                } catch (Exception ex) {
                    LOGGER.error("Failed to disable {} because of an exception.", p.configuration.name, ex);
                } finally {
                    // Released even when onDisable threw: the class loader stayed in memory and the jar locked.
                    CommandHandler.removeCommandsLoadedBy(p.classLoader);
                    for (Consumer<ClassLoader> hook : this.unloadHooks) {
                        try {
                            hook.accept(p.classLoader);
                        } catch (RuntimeException ex) {
                            LOGGER.error("Failed to release what {} registered", p.configuration.name, ex);
                        }
                    }
                    closeQuietly(p.stream, p.configuration.name);
                    closeQuietly(p.classLoader, p.configuration.name);
                }
            }
        }
        this.plugins.clear();
    }

    public void reload() {
        long millis = System.currentTimeMillis();

        synchronized (this.dispatchStateLock) {
            this.reloading = true;
            try {
                this.methods.clear();
                // The listener instances of the plugins being reloaded go with their methods: kept, the old
                // instances still received events after the reload.
                this.listenerReceivers.clear();
                this.loadPluginsInternal();
                this.registerDefaultEvents();
            } finally {
                try {
                    this.publishDispatchSnapshot();
                } finally {
                    this.reloading = false;
                }
            }
        }

        LOGGER.info(
                "Plugin Manager -> Loaded! {} plugins! ({} MS)",
                this.plugins.size(),
                System.currentTimeMillis() - millis);
    }

    private void registerDefaultEvents() {
        try {
            this.methods.add(RoomTrashing.class.getMethod("onUserWalkEvent", UserTakeStepEvent.class));
            this.methods.add(Easter.class.getMethod("onUserChangeMotto", UserSavedMottoEvent.class));
            this.methods.add(TagGame.class.getMethod("onUserLookAtPoint", RoomUnitLookAtPointEvent.class));
            this.methods.add(TagGame.class.getMethod("onUserWalkEvent", UserTakeStepEvent.class));
            this.methods.add(FreezeGame.class.getMethod("onConfigurationUpdated", EmulatorConfigUpdatedEvent.class));
            this.methods.add(PacketManager.class.getMethod("onConfigurationUpdated", EmulatorConfigUpdatedEvent.class));
            this.methods.add(
                    InteractionFootballGate.class.getMethod("onUserDisconnectEvent", UserDisconnectEvent.class));
            this.methods.add(InteractionFootballGate.class.getMethod("onUserExitRoomEvent", UserExitRoomEvent.class));
            this.methods.add(InteractionFootballGate.class.getMethod("onUserSavedLookEvent", UserSavedLookEvent.class));
            this.methods.add(RoomLookOverride.class.getMethod("onUserExitRoomEvent", UserExitRoomEvent.class));
            this.methods.add(RoomLookOverride.class.getMethod("onUserDisconnectEvent", UserDisconnectEvent.class));
            this.methods.add(RoomLookOverride.class.getMethod("onUserSavedLookEvent", UserSavedLookEvent.class));
            this.methods.add(
                    PluginManager.class.getMethod("globalOnConfigurationUpdated", EmulatorConfigUpdatedEvent.class));
            this.methods.add(WiredHighscoreManager.class.getMethod("onEmulatorLoaded", EmulatorLoadedEvent.class));
            this.methods.add(WiredManager.class.getMethod("onEmulatorLoaded", EmulatorLoadedEvent.class));
        } catch (NoSuchMethodException e) {
            LOGGER.info("Failed to define default events!");
            LOGGER.error("Caught exception", e);
        }
    }

    public Set<PolarisPlugin> getPlugins() {
        return this.plugins;
    }

    /** The client scripts of the loaded plugins, which the client loads on its own. */
    public PluginClientScripts getClientScripts() {
        return this.clientScripts;
    }

    private DispatchSnapshot currentDispatchSnapshot(Class<? extends Event> eventType) {
        DispatchSnapshot snapshot = this.dispatchSnapshot;
        if (!this.reloading
                && (snapshot.defaultHandlerCount() != this.methods.size()
                        || !snapshot.matchesPluginRegistrations(this.plugins, eventType))) {
            synchronized (this.dispatchStateLock) {
                if (!this.reloading
                        && (this.dispatchSnapshot.defaultHandlerCount() != this.methods.size()
                                || !this.dispatchSnapshot.matchesPluginRegistrations(this.plugins, eventType))) {
                    this.publishDispatchSnapshot();
                }
                snapshot = this.dispatchSnapshot;
            }
        }
        return snapshot;
    }

    private void publishDispatchSnapshot() {
        this.dispatchSnapshot =
                DispatchSnapshot.capture(this.methods, this.plugins, Map.copyOf(this.listenerReceivers));
    }

    private record HandlerInvocation(
            PolarisPlugin plugin,
            Object receiver,
            Method method,
            EventHandler annotation,
            Class<? extends Event> eventType,
            MethodHandle handle,
            boolean staticMethod) {

        private static final Comparator<HandlerInvocation> CORRECTED_ORDER =
                Comparator.comparingInt(HandlerInvocation::prioritySlot).thenComparing(HandlerInvocation::stableKey);

        static HandlerInvocation defaultHandler(Method method) {
            return create(null, null, method);
        }

        static HandlerInvocation pluginHandler(PolarisPlugin plugin, Object receiver, Method method) {
            return create(plugin, receiver, method);
        }

        private static HandlerInvocation create(PolarisPlugin plugin, Object receiver, Method method) {
            try {
                method.trySetAccessible();
                return new HandlerInvocation(
                        plugin,
                        receiver,
                        method,
                        method.getAnnotation(EventHandler.class),
                        method.getParameterTypes()[0].asSubclass(Event.class),
                        MethodHandles.lookup().unreflect(method),
                        Modifier.isStatic(method.getModifiers()));
            } catch (IllegalAccessException exception) {
                throw new IllegalStateException("Unable to cache plugin event handler " + method, exception);
            }
        }

        private String stableKey() {
            String pluginKey = "";
            if (this.plugin != null) {
                String pluginName = this.plugin.configuration == null
                        ? this.plugin.getClass().getName()
                        : this.plugin.configuration.name;
                URL[] pluginUrls = this.plugin.classLoader == null ? new URL[0] : this.plugin.classLoader.getURLs();
                pluginKey = Objects.toString(pluginName, "") + Arrays.toString(pluginUrls);
            }
            return pluginKey
                    + '|'
                    + this.method.getDeclaringClass().getName()
                    + '#'
                    + this.method.getName()
                    + Arrays.toString(this.method.getParameterTypes());
        }

        private int prioritySlot() {
            return this.annotation == null
                    ? EventPriority.NORMAL.getSlot()
                    : this.annotation.priority().getSlot();
        }

        private boolean ignoresCancelled() {
            return this.annotation != null && this.annotation.ignoreCancelled();
        }

        void invoke(Event event) {
            try {
                // The receiver is bound only for instance methods. A static @EventHandler
                // (the classic Arcturus/Morningstar pattern) unreflects to a no-receiver
                // handle, so passing this.plugin would raise WrongMethodTypeException.
                // Legacy reflection ignored the receiver for static methods; preserve that.
                if (this.staticMethod) {
                    this.handle.invoke(event);
                } else {
                    this.handle.invoke(this.receiver, event);
                }
            } catch (Throwable exception) {
                if (this.plugin == null) {
                    LOGGER.error(
                            "Could not pass default event {} to {}:{}!",
                            event.getClass().getName(),
                            this.method.getDeclaringClass().getName(),
                            this.method.getName());
                } else {
                    String pluginName = this.plugin.configuration == null
                            ? this.plugin.getClass().getName()
                            : this.plugin.configuration.name;
                    LOGGER.error(
                            "Could not pass event {} to {}", event.getClass().getName(), pluginName);
                }
                LOGGER.error("Caught exception", exception);
            }
        }
    }

    private record DispatchSnapshot(
            List<HandlerInvocation> defaultHandlers,
            Map<Class<? extends Event>, List<HandlerInvocation>> pluginHandlers,
            Map<Class<? extends Event>, List<RegistrationSource>> pluginRegistrationSources,
            List<PolarisPlugin> capturedPlugins,
            ConcurrentMap<Class<? extends Event>, HandlerLists> handlersByEventType) {

        static DispatchSnapshot empty() {
            return new DispatchSnapshot(List.of(), Map.of(), Map.of(), List.of(), new ConcurrentHashMap<>());
        }

        static DispatchSnapshot capture(
                Set<Method> methods, Set<PolarisPlugin> plugins, Map<Method, Object> receivers) {
            List<HandlerInvocation> defaults = methods.stream()
                    .filter(method -> method.getAnnotation(EventHandler.class) != null)
                    .map(HandlerInvocation::defaultHandler)
                    .toList();
            Map<Class<? extends Event>, List<HandlerInvocation>> handlers = new HashMap<>();
            Map<Class<? extends Event>, List<RegistrationSource>> registrationSources = new HashMap<>();

            for (PolarisPlugin plugin : plugins) {
                if (plugin == null) {
                    continue;
                }
                synchronized (plugin.registeredEvents) {
                    plugin.registeredEvents.forEach((eventType, registeredMethods) -> {
                        Set<Method> registeredMethodsSnapshot = Set.copyOf(registeredMethods);
                        registrationSources
                                .computeIfAbsent(eventType, _ -> new ArrayList<>())
                                .add(new RegistrationSource(plugin, registeredMethodsSnapshot));
                        List<HandlerInvocation> eventHandlers =
                                handlers.computeIfAbsent(eventType, _ -> new ArrayList<>());
                        registeredMethodsSnapshot.stream()
                                .map(method -> HandlerInvocation.pluginHandler(
                                        plugin, receivers.getOrDefault(method, plugin), method))
                                .forEach(eventHandlers::add);
                    });
                }
            }

            handlers.replaceAll((_, eventHandlers) -> List.copyOf(eventHandlers));
            registrationSources.replaceAll((_, sources) -> List.copyOf(sources));
            return new DispatchSnapshot(
                    List.copyOf(defaults),
                    Map.copyOf(handlers),
                    Map.copyOf(registrationSources),
                    plugins.stream().toList(),
                    new ConcurrentHashMap<>());
        }

        int defaultHandlerCount() {
            return this.defaultHandlers.size();
        }

        boolean hasPluginHandler(Class<? extends Event> eventType) {
            return this.pluginHandlers.containsKey(eventType);
        }

        boolean hasDefaultHandler(Class<? extends Event> eventType) {
            return this.defaultHandlers.stream()
                    .anyMatch(handler -> handler.eventType().isAssignableFrom(eventType));
        }

        boolean matchesPluginRegistrations(Set<PolarisPlugin> plugins, Class<? extends Event> eventType) {
            if (plugins.size() != this.capturedPlugins.size()) {
                return false;
            }
            for (PolarisPlugin plugin : this.capturedPlugins) {
                if (!plugins.contains(plugin)) {
                    return false;
                }
            }

            List<RegistrationSource> expectedSources =
                    this.pluginRegistrationSources.getOrDefault(eventType, List.of());
            int sourceCount = 0;

            for (PolarisPlugin plugin : this.capturedPlugins) {
                if (plugin == null) {
                    continue;
                }

                Set<Method> registeredMethods;
                synchronized (plugin.registeredEvents) {
                    registeredMethods = plugin.registeredEvents.get(eventType);
                    if (registeredMethods == null) {
                        continue;
                    }

                    RegistrationSource source = null;
                    for (RegistrationSource candidate : expectedSources) {
                        if (candidate.plugin() == plugin) {
                            source = candidate;
                            break;
                        }
                    }
                    if (source == null || !source.methods().equals(registeredMethods)) {
                        return false;
                    }
                }
                sourceCount++;
            }

            return sourceCount == expectedSources.size();
        }

        List<HandlerInvocation> handlersFor(Event event, boolean corrected) {
            Class<? extends Event> eventType = event.getClass().asSubclass(Event.class);
            HandlerLists handlers = this.handlersByEventType.computeIfAbsent(eventType, this::buildHandlerLists);
            return corrected ? handlers.corrected() : handlers.legacy();
        }

        private HandlerLists buildHandlerLists(Class<? extends Event> eventType) {
            List<HandlerInvocation> handlers = new ArrayList<>();
            this.defaultHandlers.stream()
                    .filter(handler -> handler.eventType().isAssignableFrom(eventType))
                    .forEach(handlers::add);
            handlers.addAll(this.pluginHandlers.getOrDefault(eventType, List.of()));
            List<HandlerInvocation> legacy = List.copyOf(handlers);
            handlers.sort(HandlerInvocation.CORRECTED_ORDER);
            return new HandlerLists(legacy, List.copyOf(handlers));
        }
    }

    private record RegistrationSource(PolarisPlugin plugin, Set<Method> methods) {}

    private record HandlerLists(List<HandlerInvocation> legacy, List<HandlerInvocation> corrected) {}
}
