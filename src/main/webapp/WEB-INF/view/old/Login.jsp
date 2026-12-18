<%@ include file="/WEB-INF/view/old/taglibs.jsp" %>

<ed:breadcrumbs-push label="Login" level="1"/>

<br/>

<table width="100%">
  <tr>
    <td align="center">
      <h1><spring:message code="label.login.message"/></h1>

      <form:form servletRelativeAction="/login/local" method="post" modelAttribute="form">
        <form:errors path="*" cssClass="error-msg" element="div"/>
        <table class="datatable results" style="width:300px">
          <col style="width:36%"/>
          <col style="width:64%"/>
          <tr>
            <th scope="row" class="scope-row">
              <spring:message code="label.login.username"/>:
            </th>
            <td>
              <form:input path="username" size="15" autofocus="autofocus"/>
            </td>
          </tr>
          <tr>
            <th scope="row" class="scope-row">
              <spring:message code="label.login.password"/>:
            </th>
            <td>
              <form:password path="password" size="15"/>
            </td>
          </tr>
          <tr>
            <td colspan="3">&nbsp;</td>
          </tr>
          <tr>
            <td colspan="3" align="center">
              <button type="submit" class="button">
                <spring:message code="label.login.submit"/>
              </button>
            </td>
          </tr>
        </table>
      </form:form>
    </td>
  </tr>
</table>
