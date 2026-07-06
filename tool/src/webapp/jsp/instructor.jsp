<%@ page contentType="text/html; charset=UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html lang="en">
<head><title>CertifyMe Instructor Tools</title></head>
<body>
<h1>CertifyMe Certificates</h1>

<form method="post" action="instructor/issue.htm">
    <input type="text" name="userId" placeholder="user id" required="required"/>
    <button type="submit">Issue Certificate</button>
</form>

<form method="post" action="instructor/bulk-issue.htm">
    <button type="submit">Bulk Issue for All Passing Learners</button>
</form>

<table>
    <thead>
    <tr><th>User</th><th>Status</th><th>Certificate ID</th><th>Retries</th><th>Failure Reason</th><th>Actions</th></tr>
    </thead>
    <tbody>
    <c:forEach var="cert" items="${certificates}">
        <tr>
            <td><c:out value="${cert.userId}"/></td>
            <td><c:out value="${cert.status}"/></td>
            <td><c:out value="${cert.certificateId}"/></td>
            <td><c:out value="${cert.retryCount}"/></td>
            <td><c:out value="${cert.failureReason}"/></td>
            <td>
                <form method="post" action="instructor/retry.htm" style="display:inline;">
                    <input type="hidden" name="certificateRecordId" value="${cert.id}"/>
                    <button type="submit">Retry</button>
                </form>
            </td>
        </tr>
    </c:forEach>
    </tbody>
</table>
<c:if test="${empty certificates}">
    <p>No certificates yet for this site.</p>
</c:if>
</body>
</html>
