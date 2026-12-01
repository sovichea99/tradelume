# syntax=docker/dockerfile:1

# On the machine's own processor: npm crashes when it is emulated. The result is JavaScript, so it runs on every processor.
FROM --platform=$BUILDPLATFORM node:26-slim AS build
WORKDIR /src
COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci
COPY . .
# Fixed while building. It is only the name of the backend service, the same in every environment.
ARG BACKEND_URL=http://backend:8080
ENV BACKEND_URL=$BACKEND_URL \
    BUILD_STANDALONE=1 \
    NEXT_TELEMETRY_DISABLED=1
RUN npm run build
# sharp is for next/image, which the app does not use, and it is made for one processor only.
# No other file of that kind may be left.
RUN rm -r .next/standalone/node_modules/@img .next/standalone/node_modules/sharp \
    && ! find .next/standalone \( -name '*.node' -o -name '*.so' -o -name '*.so.*' \) | grep .

FROM node:26-slim
WORKDIR /app
ENV NODE_ENV=production \
    NEXT_TELEMETRY_DISABLED=1 \
    HOSTNAME=0.0.0.0 \
    PORT=3000
COPY --from=build --chown=node:node /src/.next/standalone ./
COPY --from=build --chown=node:node /src/.next/static ./.next/static
USER 1000:1000
EXPOSE 3000
CMD ["node", "server.js"]
