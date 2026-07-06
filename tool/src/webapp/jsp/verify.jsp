<%@ page contentType="text/html; charset=UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html lang="en">
<head><title>Certificate Verification</title></head>
<body>
<h1>Certificate Verification</h1>
<c:choose>
    <c:when test="${not empty certificate}">
        <p><strong>Status:</strong> <c:out value="${certificate.status}"/></p>
        <c:if test="${not empty certificate.issuedAt}">
            <p><strong>Issued:</strong> <c:out value="${certificate.issuedAt}"/></p>
        </c:if>
        <c:if test="${not empty certificate.certificateId}">
            <p><strong>Certificate ID:</strong> <c:out value="${certificate.certificateId}"/></p>
        </c:if>
        <c:if test="${not empty certificate.verificationUrl}">
            <p><a href="${certificate.verificationUrl}" target="_blank" rel="noopener">Open on CertifyMe</a></p>
        </c:if>
    </c:when>
    <c:otherwise>
        <p>Certificate not found.</p>
    </c:otherwise>
</c:choose>
</body>
</html>
