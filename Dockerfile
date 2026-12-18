FROM tomcat:9.0.123-jre17
# Workaround for CVE-2026-114938 (Java4Shell) until a fixed JDK is available
ENV JDK_JAVA_OPTIONS=-XX:-UseBASE64Intrinsics
RUN rm -rf /usr/local/tomcat/conf/logging.properties /usr/local/tomcat/webapps/*
COPY target/xmlconv.war /usr/local/tomcat/webapps/ROOT.war
COPY docker/server.xml  /usr/local/tomcat/conf/server.xml
