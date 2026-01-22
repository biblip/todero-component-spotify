#!/usr/bin/env bash
set -euo pipefail

workspace_dir="${1:-./workspace}"
component_name="${2:-com.shellaia.verbatim.agent.dj}"
command_name="${3:-process}"
body_value="${4:-get status}"
component_module_dir="todero-spotify-component"
agent_module_dir="todero-spotify-agent"

component_jar_path="$(ls -t "${component_module_dir}/target/${component_module_dir}-"*.jar 2>/dev/null | head -n 1 || true)"
agent_jar_path="$(ls -t "${agent_module_dir}/target/${agent_module_dir}-"*.jar 2>/dev/null | head -n 1 || true)"
if [[ -z "${component_jar_path}" || -z "${agent_jar_path}" ]]; then
  mvn -pl "${component_module_dir},${agent_module_dir}" -am clean package
  component_jar_path="$(ls -t "${component_module_dir}/target/${component_module_dir}-"*.jar 2>/dev/null | head -n 1 || true)"
  agent_jar_path="$(ls -t "${agent_module_dir}/target/${agent_module_dir}-"*.jar 2>/dev/null | head -n 1 || true)"
  if [[ -z "${component_jar_path}" ]]; then
    echo "No component JAR found in ${component_module_dir}/target/. Build failed." >&2
    exit 1
  fi
  if [[ -z "${agent_jar_path}" ]]; then
    echo "No agent JAR found in ${agent_module_dir}/target/. Build failed." >&2
    exit 1
  fi
fi

mkdir -p "${workspace_dir}/components/${component_module_dir}"
cp "${component_jar_path}" "${workspace_dir}/components/${component_module_dir}/${component_module_dir}.jar"
mkdir -p "${workspace_dir}/components/${agent_module_dir}"
cp "${agent_jar_path}" "${workspace_dir}/components/${agent_module_dir}/${agent_module_dir}.jar"
if [[ -f "${agent_module_dir}/.env" ]]; then
  cp "${agent_module_dir}/.env" "${workspace_dir}/components/${agent_module_dir}/.env"
fi

echo "Copied ${component_jar_path} -> ${workspace_dir}/components/${component_module_dir}/${component_module_dir}.jar"
echo "Copied ${agent_jar_path} -> ${workspace_dir}/components/${agent_module_dir}/${agent_module_dir}.jar"
if [[ -f "${agent_module_dir}/.env" ]]; then
  echo "Copied ${agent_module_dir}/.env -> ${workspace_dir}/components/${agent_module_dir}/.env"
fi

shift 4 || true

java "-agentlib:jdwp=transport=dt_socket,server=y,suspend=y,address=*:5005" \
  -jar ./todero-runner.jar \
  --workspace-dir "${workspace_dir}" \
  --server-type AI \
  --component "${component_name}" \
  --command "${command_name}" \
  --body "${body_value}" \
  "$@"
