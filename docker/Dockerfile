# srcML packages, one stage per architecture, selected below through the
# BUILDARCH (machine running the build) and TARGETARCH (image platform) args.
FROM scratch AS srcml-amd64
ADD https://github.com/srcML/srcML/releases/download/v1.2.0/srcml_1.2.0-1_ubuntu26.04_amd64.deb /srcml.deb

FROM scratch AS srcml-arm64
ADD https://github.com/srcML/srcML/releases/download/v1.2.0/srcml_1.2.0-1_ubuntu26.04_arm64.deb /srcml.deb

FROM srcml-${BUILDARCH} AS srcml-build
FROM srcml-${TARGETARCH} AS srcml-target

# GumTree is platform independent: compile and test it once, natively on the
# build machine, instead of once per target platform under emulation.
FROM --platform=$BUILDPLATFORM ubuntu:resolute AS build-stage

ARG DEBIAN_FRONTEND=noninteractive
ENV TZ=GMT
ENV LANG=C.UTF-8

# Install all dependencies
COPY --from=srcml-build /srcml.deb /tmp/srcml.deb
RUN apt-get update && \
    apt-get install -y --no-install-recommends openjdk-25-jdk-headless /tmp/srcml.deb

# Compile gumtree
COPY . /opt/gumtree
RUN /opt/gumtree/gradlew -PtestExternal -p /opt/gumtree build

FROM ubuntu:resolute AS final-stage

ARG DEBIAN_FRONTEND=noninteractive
ENV TZ=GMT
ENV LANG=C.UTF-8

# Copy gumtree distribution from build-stage.
COPY --from=build-stage /opt/gumtree/dist/build/install/gumtree/ /opt/gumtree
# Copy the srcML package matching the image platform.
COPY --from=srcml-target /srcml.deb /tmp/srcml.deb

# Install all dependencies
RUN apt-get update && \
    apt-get install -y --no-install-recommends openjdk-25-jre-headless /tmp/srcml.deb && \
    rm -rf /var/cache/apt/archives /var/lib/apt/lists/* /tmp/srcml.deb && \
    mkdir -p /left /right

VOLUME /left /right

# Expose port 4567 for webdiff
EXPOSE 4567

ENTRYPOINT ["/opt/gumtree/bin/gumtree"]
