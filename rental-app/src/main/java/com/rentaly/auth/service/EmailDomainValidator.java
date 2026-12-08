package com.rentaly.auth.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.naming.Context;
import javax.naming.NameNotFoundException;
import javax.naming.NamingException;
import javax.naming.directory.Attribute;
import javax.naming.directory.Attributes;
import javax.naming.directory.DirContext;
import javax.naming.directory.InitialDirContext;
import java.util.Hashtable;

@Component
public class EmailDomainValidator {

    private static final Logger log = LoggerFactory.getLogger(EmailDomainValidator.class);

    public enum Result {
        MAIL_ROUTE_FOUND,
        DOMAIN_NOT_FOUND,
        INCONCLUSIVE
    }

    public Result validate(String domain) {
        Hashtable<String, String> environment = new Hashtable<>();
        environment.put(Context.INITIAL_CONTEXT_FACTORY, "com.sun.jndi.dns.DnsContextFactory");
        environment.put("com.sun.jndi.dns.timeout.initial", "1500");
        environment.put("com.sun.jndi.dns.timeout.retries", "1");

        DirContext context = null;
        try {
            context = new InitialDirContext(environment);
            if (hasRecords(context, domain, "MX")
                    || hasRecords(context, domain, "A")
                    || hasRecords(context, domain, "AAAA")) {
                return Result.MAIL_ROUTE_FOUND;
            }
            return Result.DOMAIN_NOT_FOUND;
        } catch (NamingException ex) {
            log.warn("Email domain DNS validation was inconclusive; exceptionType={}",
                    ex.getClass().getSimpleName());
            return Result.INCONCLUSIVE;
        } finally {
            if (context != null) {
                try {
                    context.close();
                } catch (NamingException ex) {
                    log.debug("Could not close DNS lookup context; exceptionType={}",
                            ex.getClass().getSimpleName());
                }
            }
        }
    }

    private boolean hasRecords(DirContext context, String domain, String recordType)
            throws NamingException {
        try {
            Attributes attributes = context.getAttributes(domain, new String[]{recordType});
            Attribute records = attributes.get(recordType);
            return records != null && records.size() > 0;
        } catch (NameNotFoundException ex) {
            return false;
        }
    }
}
