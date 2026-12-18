<%@ page buffer="100kb" pageEncoding="utf-8" contentType="text/html; charset=utf-8" %>
<%@ include file="/WEB-INF/view/old/taglibs.jsp" %>

<ed:breadcrumbs-push label="XML Services" url="/index.jsp" level="0"/>

<!DOCTYPE html>
<html xmlns="http://www.w3.org/1999/xhtml" lang="en">
<head>
  <title>
    <tiles:importAttribute name="title" scope="request"/>
    <spring:message code="${requestScope['title']}"/>
  </title>
  <sec:csrfMetaTags/>
  <meta http-equiv="Content-Type" content="text/html; charset=utf-8"/>

  <link rel="stylesheet" type="text/css" href="<c:url value='/static/css/print.css?v=2'/>" media="print"/>
  <link rel="stylesheet" type="text/css" href="<c:url value='/static/css//handheld.css?v=2'/>" media="handheld"/>
  <link rel="stylesheet" type="text/css" href="<c:url value='/static/css/screen.css?v=2'/>" media="screen"/>
  <link rel="stylesheet" type="text/css" href="<c:url value='/static/css/xmlconv.css?v=2'/>" media="screen" />
  <link rel="stylesheet" type="text/css" href="<c:url value='/static/webjars/foundation/dist/css/foundation.min.css?v=2'/>" media="screen"/>
  <link rel="stylesheet" type="text/css" href="<c:url value='/static/css/main.css?v=2'/>" media="screen"/>
  <link rel="shortcut icon" href="<c:url value='/static/images/favicon.ico'/>" type="image/x-icon"/>
  <!-- jQuery javascripts and css-->
  <link href="<c:url value='/static/webjars/jquery-ui/jquery-ui.css?v=2'/>" rel="stylesheet" type="text/css"/>
  <script type="text/javascript" src="<c:url value='/static/webjars/jquery/jquery.min.js?v=2'/>"></script>
  <script type="text/javascript" src="<c:url value='/static/webjars/jquery-ui/jquery-ui.js?v=2'/>"></script>
  <script type="text/javascript" src="<c:url value='/static/webjars/jquery-validation/jquery.validate.js?v=2'/>"></script>
  <!-- local javascripts -->
  <script type="text/javascript" src="<c:url value='/static/js/admin.js?v=2'/>"></script>
  <script type="text/javascript" src="<c:url value='/static/js/pageops.js?v=2'/>"></script>
  <%--<script type="text/javascript" src="/static/js/foundation.js"></script>--%>
  <tiles:insertAttribute name="specific_header" ignore="true"/>
</head>
<body>
  <tiles:insertAttribute name="header"/>
  <tiles:insertAttribute name="messages"/>
  <tiles:insertAttribute name="body"/>
  <tiles:insertAttribute name="footer"/>
</body>

</html>
