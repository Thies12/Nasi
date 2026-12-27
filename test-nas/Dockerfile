# Test-NAS voor Nasi: alleen voor ontwikkelen, de wachtwoorden staan hier open en bloot.
FROM alpine:3.20 AS seed
RUN apk add --no-cache ffmpeg
COPY seed.sh /seed.sh
RUN sh /seed.sh /data

FROM alpine:3.20
RUN apk add --no-cache samba samba-common-tools \
    && for user in persoon1 persoon2; do \
         adduser -D -H "$user" \
         && printf 'test-%s\ntest-%s\n' "$user" "$user" | smbpasswd -a -s "$user"; \
       done
COPY --from=seed /data /data
COPY smb.conf /etc/samba/smb.conf
RUN for user in persoon1 persoon2; do \
      chown -R "$user:$user" "/data/$user" && chmod 700 "/data/$user"; \
    done \
    && chown -R persoon1:persoon1 /data/testshare && chmod -R u=rwX,go=rX /data/testshare
EXPOSE 445
CMD ["smbd", "--foreground", "--no-process-group", "--debug-stdout"]
