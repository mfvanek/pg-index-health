/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection.host;

import io.github.mfvanek.pg.model.validation.Validators;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * A base implementation of {@link PgUrlParser} for URLs of the form
 * {@code <prefix>[user:password@]host-1[:port-1][,host-2[:port-2]][/database][?param=value]}.
 * <p>
 * The port of a host is optional and defaults to {@code 5432}, as in the PostgreSQL drivers.
 * The list of hosts ends at the first {@code /} or {@code ?} after the prefix (or {@code #} if the URL may contain a fragment),
 * so query parameters may contain any characters.
 * IPv6 addresses are not supported.
 *
 * @author Ivan Vakhrushev
 * @since 0.61.0
 */
abstract sealed class AbstractPgUrlParser implements PgUrlParser permits JdbcPgUrlParserImpl, R2dbcPgUrlParserImpl {

    private static final String ANY_SERVER_TYPE = "targetServerType=any";
    private static final String MASKED_CREDENTIALS = "*****";
    // A value ends only at '&': '#' is an ordinary character in a JDBC URL, so stopping at it would expose the rest of the password
    private static final Pattern PASSWORD_PARAMETER = Pattern.compile("([?&](?:ssl)?password=)[^&]*", Pattern.CASE_INSENSITIVE);
    private static final Pattern HOST_WITH_PORT = Pattern.compile("[^:\\s]+:\\d{1,5}");
    private static final String PREFIX_END = "://";
    private static final int DEFAULT_PORT = 5432;

    private final Set<String> supportedPrefixes;
    private final Set<String> primaryServerTypes;
    private final Set<String> replicaServerTypes;
    private final Map<String, String> defaultUrlParameters;

    /**
     * Constructs a parser.
     *
     * @param supportedPrefixes    prefixes of supported URLs; each of them ends with {@code ://} and contains it exactly once
     * @param primaryServerTypes   URL parameters that set the primary as the target server type
     * @param replicaServerTypes   URL parameters that set a replica as the target server type
     * @param defaultUrlParameters default parameters of a common URL to the primary
     */
    AbstractPgUrlParser(final Set<String> supportedPrefixes,
                        final Set<String> primaryServerTypes,
                        final Set<String> replicaServerTypes,
                        final Map<String, String> defaultUrlParameters) {
        this.supportedPrefixes = Set.copyOf(supportedPrefixes);
        this.primaryServerTypes = Set.copyOf(primaryServerTypes);
        this.replicaServerTypes = Set.copyOf(replicaServerTypes);
        this.defaultUrlParameters = Map.copyOf(defaultUrlParameters);
    }

    /**
     * Returns the prefix of a URL to a single host built from a URL with the given prefix.
     *
     * @param prefix a supported prefix
     * @return the prefix of a single-host URL
     */
    abstract String toSingleHostPrefix(String prefix);

    /**
     * Returns the prefix of a common URL to several hosts built from URLs with the given prefix.
     *
     * @param prefix a supported prefix
     * @return the prefix of a common URL
     */
    abstract String toCommonUrlPrefix(String prefix);

    /**
     * Checks if a URL with the given prefix may contain several hosts.
     *
     * @param prefix a supported prefix
     * @return {@code true} if several hosts are allowed
     */
    abstract boolean allowsMultipleHosts(String prefix);

    /**
     * Checks if a URL may contain credentials ({@code user:password@}) before hosts.
     *
     * @return {@code true} if credentials are allowed
     */
    abstract boolean allowsCredentials();

    /**
     * Returns the character that starts a fragment of a URL ({@code #...}), which is not a part of the hosts or the database name.
     *
     * @return {@code "#"} or an empty string if the URL cannot contain a fragment
     */
    abstract String fragmentStart();

    /**
     * {@inheritDoc}
     */
    @Override
    public final boolean supports(final String pgUrl) {
        return pgUrl != null && findPrefix(pgUrl) != null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final List<Map.Entry<String, Integer>> extractHostNames(final String pgUrl) {
        return parse(pgUrl).hosts().stream()
            .map(h -> {
                final String[] hostToPort = h.split(":");
                return Map.entry(hostToPort[0], Integer.valueOf(hostToPort[1]));
            })
            .distinct()
            .sorted(Map.Entry.comparingByKey())
            .toList();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final List<Map.Entry<String, String>> extractNameWithPortAndUrlForEachHost(final String pgUrl) {
        // For example, jdbc:postgresql://host-1:6432/db_name?param=value
        final ParsedUrl parsedUrl = parse(pgUrl);
        final String singleHostPrefix = toSingleHostPrefix(parsedUrl.prefix());
        final String dbNameWithParamsForReplica = convertToReplicaConnectionString(parsedUrl.dbNameWithParams());
        return parsedUrl.hosts().stream()
            .distinct()
            .sorted()
            .map(h -> Map.entry(h, singleHostPrefix + parsedUrl.credentials() + h + dbNameWithParamsForReplica))
            .toList();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final boolean isReplicaUrl(final String pgUrl) {
        final String dbNameWithParams = parse(pgUrl).dbNameWithParams();
        return replicaServerTypes.stream().anyMatch(dbNameWithParams::contains);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final String buildCommonUrlToPrimary(final Set<String> pgUrls,
                                                final Map<String, String> urlParameters) {
        Objects.requireNonNull(pgUrls, "pgUrls cannot be null");
        if (pgUrls.isEmpty()) {
            throw new IllegalArgumentException("pgUrls cannot be empty");
        }
        final String additionalUrlParams = constructUrlParameters(urlParameters);
        final List<ParsedUrl> parsedUrls = pgUrls.stream()
            .map(this::parse)
            .toList();
        final Set<String> commonUrlPrefixes = parsedUrls.stream()
            .map(u -> toCommonUrlPrefix(u.prefix()))
            .collect(Collectors.toSet());
        if (commonUrlPrefixes.size() > 1) {
            throw new IllegalArgumentException("pgUrls cannot mix URLs with different schemes: " + commonUrlPrefixes.stream().sorted().toList());
        }
        return commonUrlPrefixes.iterator().next() + parsedUrls.stream()
            .map(u -> String.join(",", u.hosts()))
            .sorted()
            .collect(Collectors.joining(",")) +
            extractDatabaseName(pgUrls.iterator().next()) + additionalUrlParams;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final String maskCredentials(final String pgUrl) {
        final String prefix = validate(pgUrl);
        final int hostsEnd = findHostsEnd(pgUrl, prefix);
        final String authority = pgUrl.substring(prefix.length(), hostsEnd);
        final int credentialsEnd = authority.lastIndexOf('@');
        final String maskedAuthority = credentialsEnd == -1 ? authority : MASKED_CREDENTIALS + authority.substring(credentialsEnd);
        final String maskedDbNameWithParams = PASSWORD_PARAMETER.matcher(pgUrl.substring(hostsEnd)).replaceAll("$1" + MASKED_CREDENTIALS);
        return prefix + maskedAuthority + maskedDbNameWithParams;
    }

    /**
     * Constructs a query string from default and provided URL parameters.
     *
     * @param urlParameters a map of additional URL parameters
     * @return the constructed query string, prefixed by {@code ?}
     */
    String constructUrlParameters(final Map<String, String> urlParameters) {
        final Map<String, String> jointUrlParameters = new TreeMap<>(Objects.requireNonNull(urlParameters, "urlParameters cannot be null"));
        defaultUrlParameters.forEach(jointUrlParameters::putIfAbsent);

        final String additionalParameters = jointUrlParameters.entrySet().stream()
            .map(e -> e.getKey() + "=" + e.getValue())
            .collect(Collectors.joining("&"));
        return "?" + additionalParameters;
    }

    /**
     * Extracts the database name from a PostgreSQL connection URL.
     *
     * @param pgUrl a PostgreSQL connection URL
     * @return the database name with a leading slash
     * @throws IllegalArgumentException if the URL is invalid or does not contain a database name
     */
    String extractDatabaseName(final String pgUrl) {
        final String dbNameWithParams = parse(pgUrl).dbNameWithParams();
        final String dbName = dbNameWithParams.substring(0, findEndOfPart(dbNameWithParams, 0, "?" + fragmentStart()));
        if (dbName.length() <= 1) {
            throw new IllegalArgumentException("pgUrls contains a connection string without a database name: " + maskCredentials(pgUrl));
        }
        return dbName;
    }

    /**
     * Validates that a URL is not blank and has a format supported by this parser.
     *
     * @param pgUrl a PostgreSQL connection URL
     * @return the supported prefix of the URL
     * @throws IllegalArgumentException if the URL is blank or has an unsupported format
     */
    String validate(final String pgUrl) {
        Validators.notBlank(pgUrl, "pgUrl");
        final String prefix = findPrefix(pgUrl);
        if (prefix == null) {
            throw new IllegalArgumentException("pgUrl has invalid format");
        }
        return prefix;
    }

    /**
     * Finds the supported prefix of a URL: the part up to the first {@code ://} inclusive.
     *
     * @param pgUrl a PostgreSQL connection URL
     * @return the supported prefix or {@code null} if the URL has an unsupported format
     */
    @Nullable
    private String findPrefix(final String pgUrl) {
        final int prefixEnd = pgUrl.indexOf(PREFIX_END);
        if (prefixEnd == -1) {
            return null;
        }
        final String prefix = pgUrl.substring(0, prefixEnd + PREFIX_END.length());
        return supportedPrefixes.contains(prefix) ? prefix : null;
    }

    /**
     * Splits a PostgreSQL connection URL into the prefix, the hosts (skipping credentials) and the rest of the URL.
     *
     * @param pgUrl the PostgreSQL connection URL
     * @return the parsed URL
     */
    private ParsedUrl parse(final String pgUrl) {
        final String prefix = validate(pgUrl);
        final int hostsEnd = findHostsEnd(pgUrl, prefix);
        final String authority = pgUrl.substring(prefix.length(), hostsEnd);
        final int credentialsEnd = authority.lastIndexOf('@');
        if (credentialsEnd != -1 && !allowsCredentials()) {
            throw new IllegalArgumentException("pgUrl cannot contain credentials");
        }
        final String allHostsWithPort = authority.substring(credentialsEnd + 1);
        if (allHostsWithPort.isEmpty()) {
            throw new IllegalArgumentException("pgUrl must contain at least one host");
        }
        final List<String> hosts = Arrays.stream(allHostsWithPort.split(",", -1))
            .map(this::toValidHostWithPort)
            .toList();
        if (hosts.size() > 1 && !allowsMultipleHosts(prefix)) {
            throw new IllegalArgumentException("pgUrl with prefix " + prefix + " cannot contain multiple hosts");
        }
        return new ParsedUrl(prefix, authority.substring(0, credentialsEnd + 1), hosts, pgUrl.substring(hostsEnd));
    }

    private String toValidHostWithPort(final String host) {
        if (host.isBlank()) {
            throw new IllegalArgumentException("pgUrl cannot contain an empty host");
        }
        final String hostWithPort = host.indexOf(':') == -1 ? host + ':' + DEFAULT_PORT : host;
        if (!HOST_WITH_PORT.matcher(hostWithPort).matches()) {
            // The host is not printed: it may be a part of credentials with an unencoded '/' or '?'
            throw new IllegalArgumentException("pgUrl contains an invalid host: the expected format is host:port");
        }
        return hostWithPort;
    }

    private int findHostsEnd(final String pgUrl, final String prefix) {
        return findEndOfPart(pgUrl, prefix.length(), "/?" + fragmentStart());
    }

    /**
     * Finds the first occurrence of any of the given delimiters.
     *
     * @param value      a string to search in
     * @param fromIndex  the index to start the search from
     * @param delimiters characters that end the part
     * @return the index of the first delimiter or the length of the string if there is no delimiter
     */
    private static int findEndOfPart(final String value, final int fromIndex, final String delimiters) {
        for (int i = fromIndex; i < value.length(); ++i) {
            if (delimiters.indexOf(value.charAt(i)) != -1) {
                return i;
            }
        }
        return value.length();
    }

    private String convertToReplicaConnectionString(final String dbNameWithParams) {
        for (final String serverType : primaryServerTypes) {
            if (dbNameWithParams.contains(serverType)) {
                return dbNameWithParams.replace(serverType, ANY_SERVER_TYPE);
            }
        }
        return dbNameWithParams;
    }

    /**
     * Parts of a PostgreSQL connection URL.
     *
     * @param prefix           the supported prefix of the URL
     * @param credentials      credentials before hosts with the trailing {@code @} ({@code user:password@}); may be empty
     * @param hosts            hosts in the {@code host:port} form
     * @param dbNameWithParams the rest of the URL after hosts: the database name and parameters; may be empty
     */
    private record ParsedUrl(String prefix, String credentials, List<String> hosts, String dbNameWithParams) {
    }
}
