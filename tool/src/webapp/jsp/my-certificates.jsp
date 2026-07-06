<%@ page contentType="text/html; charset=UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html lang="en">
<head><title>My Certificates</title></head>
<body>
<h1>My Certificates</h1>
<c:choose>
    <c:when test="${not empty certificates}">
        <table>
            <thead><tr><th>Site</th><th>Status</th><th>Issued</th><th>Actions</th></tr></thead>
            <tbody>
            <c:forEach var="cert" items="${certificates}">
                <tr>
                    <td><c:out value="${cert.siteId}"/></td>
                    <td><c:out value="${cert.status}"/></td>
                    <td><c:out value="${cert.issuedAt}"/></td>
                    <td>
                        <c:if test="${not empty cert.verificationUrl}">
                            <a href="${cert.verificationUrl}" target="_blank" rel="noopener">View Certificate</a>
                        </c:if>
                        <a href="verify/${cert.id}.htm">Verify</a>
                    </td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
    </c:when>
    <c:otherwise>
        <p>No certificates yet. They'll appear here once you pass a course.</p>
    </c:otherwise>
</c:choose>
</body>
</html>
