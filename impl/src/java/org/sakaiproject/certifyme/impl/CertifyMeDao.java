package org.sakaiproject.certifyme.impl;

import java.util.List;

import org.hibernate.Session;
import org.springframework.orm.hibernate5.support.HibernateDaoSupport;

import org.sakaiproject.certifyme.model.CertifyMeCertificateRecord;
import org.sakaiproject.certifyme.model.CertifyMeConfigRecord;

/**
 * Persistence for the two CertifyMe entities. Deliberately thin - Spring's
 * {@link HibernateDaoSupport} gives us the current {@link Session}, and
 * callers (the service impl) own transaction boundaries via Spring's
 * declarative transactions, matching the rest of the codebase's Hibernate
 * usage pattern.
 */
public class CertifyMeDao extends HibernateDaoSupport {

    public CertifyMeConfigRecord getConfiguration() {
        List<CertifyMeConfigRecord> results = getHibernateTemplate().loadAll(CertifyMeConfigRecord.class);
        return results.isEmpty() ? null : results.get(0);
    }

    public void saveConfiguration(CertifyMeConfigRecord config) {
        getHibernateTemplate().saveOrUpdate(config);
    }

    public CertifyMeCertificateRecord getByUserAndSite(String userId, String siteId) {
        Session session = getSessionFactory().getCurrentSession();
        return session
                .createQuery(
                        "from CertifyMeCertificateRecord where userId = :userId and siteId = :siteId",
                        CertifyMeCertificateRecord.class)
                .setParameter("userId", userId)
                .setParameter("siteId", siteId)
                .uniqueResultOptional()
                .orElse(null);
    }

    public CertifyMeCertificateRecord getById(String id) {
        return getHibernateTemplate().get(CertifyMeCertificateRecord.class, id);
    }

    @SuppressWarnings("unchecked")
    public List<CertifyMeCertificateRecord> getByUser(String userId) {
        Session session = getSessionFactory().getCurrentSession();
        return session
                .createQuery("from CertifyMeCertificateRecord where userId = :userId order by created desc")
                .setParameter("userId", userId)
                .list();
    }

    @SuppressWarnings("unchecked")
    public List<CertifyMeCertificateRecord> getBySite(String siteId) {
        Session session = getSessionFactory().getCurrentSession();
        return session
                .createQuery("from CertifyMeCertificateRecord where siteId = :siteId order by created desc")
                .setParameter("siteId", siteId)
                .list();
    }

    public void save(CertifyMeCertificateRecord record) {
        getHibernateTemplate().saveOrUpdate(record);
    }
}
