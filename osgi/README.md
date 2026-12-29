# MangalaGo OSGi runtime

Step 7A provides a local Apache Felix runtime and a health servlet. Maven and bnd build the web bundle, Felix Declarative Services registers the servlet, and the Felix Jetty HTTP Whiteboard serves it.

## Run locally

Use Java 17 or newer and Maven. From the repository root, run these in PowerShell.

```powershell
cd osgi
mvn package biz.aQute.bnd:bnd-run-maven-plugin:7.1.0:run
```

Keep the terminal open and visit [the health endpoint](http://127.0.0.1:8081/api/health). Expect HTTP 200 with this JSON.

```json
{"status":"UP","runtime":"osgi"}
```

Press `Ctrl+C` in the terminal to stop Felix. The launch settings are in `local.bndrun`. Step 7B will connect the existing React UI and the Penang trip data.
