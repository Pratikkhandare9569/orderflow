FROM mcr.microsoft.com/devcontainers/java:1-21-bookworm

# The base image ships a Yarn apt source whose signing key has expired, which makes
# "apt-get update" fail while the docker-in-docker feature installs. We don't use Yarn.
RUN grep -rl yarnpkg /etc/apt/sources.list.d/ | xargs -r rm -f
