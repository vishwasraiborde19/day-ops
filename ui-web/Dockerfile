# UI image: the static files behind nginx. No build stage. Build context is the ui-web/ folder:
#   docker build -t dayops-ui ui-web
FROM nginxinc/nginx-unprivileged:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY index.html styles.css icon.svg /usr/share/nginx/html/
COPY js /usr/share/nginx/html/js
EXPOSE 8080
