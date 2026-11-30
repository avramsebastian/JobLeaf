# Local Apache for trying the built frontend with its .htaccess, the same way an Apache host would serve it.
# Build the frontend first (npm run build), then from the frontend folder:
#   docker build -f apache/Dockerfile -t jobleaf-frontend-apache .
#   docker run --rm -p 8088:80 --name jobleaf-frontend-apache jobleaf-frontend-apache
# and open http://localhost:8088
FROM httpd:2.4-alpine

# The default httpd.conf ignores .htaccess files and has the two modules it needs switched off:
#  - mod_rewrite (React routes, blocking hidden folders) and mod_headers (security headers)
#  - AllowOverride All lets the .htaccess in the site folder change the configuration
#  - ServerTokens Prod / ServerSignature Off: the Server header says only "Apache", not its version
RUN sed -i \
        -e 's/^#LoadModule rewrite_module/LoadModule rewrite_module/' \
        -e 's/^#LoadModule headers_module/LoadModule headers_module/' \
        /usr/local/apache2/conf/httpd.conf \
    && sed -i '/<Directory "\/usr\/local\/apache2\/htdocs">/,/<\/Directory>/ s/AllowOverride None/AllowOverride All/' \
        /usr/local/apache2/conf/httpd.conf \
    && printf 'ServerTokens Prod\nServerSignature Off\n' >> /usr/local/apache2/conf/httpd.conf \
    && rm -rf /usr/local/apache2/htdocs/*

# dist/ already contains .htaccess: Vite copies everything from public/ into the build
COPY dist/ /usr/local/apache2/htdocs/
