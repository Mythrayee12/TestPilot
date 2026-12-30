FROM mcr.microsoft.com/playwright:v1.50.0-noble

WORKDIR /app
COPY package.json ./
RUN npm install --no-audit --no-fund
COPY server.mjs ./

EXPOSE 4100
CMD ["node", "server.mjs"]
