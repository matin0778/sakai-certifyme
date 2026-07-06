<%@ page contentType="text/html; charset=UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<!DOCTYPE html>
<html lang="en">
<head><title>CertifyMe Configuration</title></head>
<body>
<h1>CertifyMe Configuration</h1>

<c:if test="${saved}">
    <p class="success">Configuration saved.</p>
</c:if>

<form:form modelAttribute="config" action="config.htm" method="post">
    <p>
        <label><form:checkbox path="enabled"/> Enabled</label>
    </p>
    <p>
        <label>Server</label>
        <form:select path="server">
            <c:forEach var="s" items="${servers}">
                <form:option value="${s.key}"><c:out value="${s.label}"/></form:option>
            </c:forEach>
        </form:select>
    </p>
    <p>
        <label>API Token</label>
        <form:password path="apiToken" showPassword="false"/>
    </p>
    <p>
        <label>Template ID</label>
        <form:input path="templateId"/>
    </p>
    <p>
        <label>Text (free label shown on the credential)</label>
        <form:input path="text"/>
    </p>
    <p>
        <label>Verify mode</label>
        <form:select path="verifyMode">
            <form:option value="None">None</form:option>
            <form:option value="SSN">SSN</form:option>
            <form:option value="Code">Code</form:option>
            <form:option value="Passport Number">Passport Number</form:option>
        </form:select>
    </p>
    <p>
        <label>Verify code</label>
        <form:input path="verifyCode"/>
    </p>
    <p>
        <label>License number</label>
        <form:input path="licenseNumber"/>
    </p>
    <p>
        <label>Custom fields (one FieldName=value per line; supports {course_name}, {student_name}, {student_email}, {date})</label><br/>
        <form:textarea path="customFields" rows="4" cols="60"/>
    </p>
    <p>
        <label><form:checkbox path="autoIssueCertificates"/> Auto issue certificates when a student passes</label>
    </p>
    <p>
        <label>Passing score (%)</label>
        <form:input path="passingScore"/>
    </p>
    <p>
        <label>API timeout (seconds)</label>
        <form:input path="apiTimeoutSeconds"/>
    </p>
    <p>
        <label>API max retries</label>
        <form:input path="apiMaxRetries"/>
    </p>
    <p><button type="submit">Save</button></p>
</form:form>
</body>
</html>
