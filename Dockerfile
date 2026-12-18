FROM tomcat:9.0.124-jre17 AS tomcat
RUN rm -rf /usr/local/tomcat/conf/logging.properties /usr/local/tomcat/webapps/* /usr/local/tomcat/webapps.dist
COPY target/xmlconv.war /usr/local/tomcat/webapps/ROOT.war
COPY docker/server.xml  /usr/local/tomcat/conf/server.xml
# Folders the app writes outside the volume (Distroless has no shell to create them)
RUN mkdir -p /opt/cache /var/tmp/xmlconv/acl

FROM gcr.io/distroless/java17-debian13:nonroot
COPY --from=tomcat --chown=932:932 /usr/local/tomcat /usr/local/tomcat
COPY --from=tomcat --chown=932:932 /opt/cache /opt/cache
COPY --from=tomcat --chown=932:932 /var/tmp/xmlconv /var/tmp/xmlconv
WORKDIR /usr/local/tomcat
EXPOSE 8080
USER 932:932
# Same java command catalina.sh runs (Distroless has no shell to run the script)
ENTRYPOINT ["java", \
    "--add-opens=java.base/java.lang=ALL-UNNAMED", \
    "--add-opens=java.base/java.io=ALL-UNNAMED", \
    "--add-opens=java.base/java.util=ALL-UNNAMED", \
    "--add-opens=java.base/java.util.concurrent=ALL-UNNAMED", \
    "--add-opens=java.rmi/sun.rmi.transport=ALL-UNNAMED", \
    "-Djava.protocol.handler.pkgs=org.apache.catalina.webresources", \
    "-Dcatalina.base=/usr/local/tomcat", \
    "-Dcatalina.home=/usr/local/tomcat", \
    "-Djava.io.tmpdir=/usr/local/tomcat/temp", \
    "-classpath", "/usr/local/tomcat/bin/bootstrap.jar:/usr/local/tomcat/bin/tomcat-juli.jar", \
    "org.apache.catalina.startup.Bootstrap", "start"]
