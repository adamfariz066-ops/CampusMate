FROM php:8.3-apache
RUN docker-php-ext-install pdo_mysql \
 && sed -i 's#/var/www/html#/var/www/campusmate/public#' /etc/apache2/sites-available/000-default.conf \
 && printf '<Directory /var/www/campusmate/public>\n  AllowOverride All\n</Directory>\n' > /etc/apache2/conf-enabled/campusmate.conf
COPY . /var/www/campusmate
RUN mkdir -p /var/www/campusmate/cache && chown www-data /var/www/campusmate/cache
