import os
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(os.getcwd())

# Collect all pom.xml files under workspace
poms = []
for dirpath, dirnames, filenames in os.walk(ROOT):
    for filename in filenames:
        if filename == 'pom.xml':
            poms.append(Path(dirpath) / filename)

ns = {'m': 'http://maven.apache.org/POM/4.0.0'}

# Helper to build an index of property values and dependency management versions.
properties = {}
dep_mgmt = {}

# Parse root pom if exists at root of workspace
root_pom = ROOT / 'pom.xml'
if root_pom.exists():
    try:
        tree = ET.parse(root_pom)
        root = tree.getroot()
        for props in root.findall('m:properties', ns):
            for child in props:
                if child.tag.startswith('{'):
                    name = child.tag.split('}', 1)[1]
                else:
                    name = child.tag
                properties[name] = child.text.strip() if child.text else ''
        dm = root.find('m:dependencyManagement', ns)
        if dm is not None:
            deps = dm.find('m:dependencies', ns)
            if deps is not None:
                for dep in deps.findall('m:dependency', ns):
                    gid = dep.find('m:groupId', ns)
                    aid = dep.find('m:artifactId', ns)
                    ver = dep.find('m:version', ns)
                    if gid is not None and aid is not None and ver is not None:
                        key = (gid.text.strip(), aid.text.strip())
                        dep_mgmt[key] = ver.text.strip()
    except ET.ParseError as e:
        print(f"Failed to parse root pom.xml: {e}", file=sys.stderr)

# function to resolve property references like ${foo}
property_pattern = re.compile(r'\$\{([^}]+)\}')

def resolve(text):
    if not text:
        return text
    def repl(match):
        key = match.group(1)
        return properties.get(key, match.group(0))
    return property_pattern.sub(repl, text)

results = []

for pom in sorted(poms):
    try:
        lines = pom.read_text(encoding='utf-8').splitlines()
    except Exception:
        lines = pom.read_text(encoding='latin-1').splitlines()

    # Minimal parse to get direct dependencies and line numbers.
    dep_start = False
    within_dependencies = False
    current_dep = None
    current_lines = {}
    for idx, line in enumerate(lines, 1):
        stripped = line.strip()
        if '<dependencies>' in stripped and '</dependencies>' not in stripped:
            if not dep_start:
                within_dependencies = True
                dep_start = True
        if within_dependencies and '<dependency>' in stripped:
            current_dep = {'groupId': None, 'artifactId': None, 'version': None, 'scope': None, 'type': None, 'line': idx}
        if current_dep is not None:
            if '<groupId>' in stripped and '</groupId>' in stripped:
                current_dep['groupId'] = re.sub(r'.*<groupId>(.*)</groupId>.*', r'\1', stripped).strip()
            elif '<artifactId>' in stripped and '</artifactId>' in stripped:
                current_dep['artifactId'] = re.sub(r'.*<artifactId>(.*)</artifactId>.*', r'\1', stripped).strip()
            elif '<version>' in stripped and '</version>' in stripped:
                current_dep['version'] = re.sub(r'.*<version>(.*)</version>.*', r'\1', stripped).strip()
            elif '<scope>' in stripped and '</scope>' in stripped:
                current_dep['scope'] = re.sub(r'.*<scope>(.*)</scope>.*', r'\1', stripped).strip()
            elif '<type>' in stripped and '</type>' in stripped:
                current_dep['type'] = re.sub(r'.*<type>(.*)</type>.*', r'\1', stripped).strip()
        if current_dep is not None and '</dependency>' in stripped:
            # finalize direct dependency
            if current_dep['groupId'] and current_dep['artifactId']:
                version = current_dep['version']
                if version:
                    version = resolve(version)
                else:
                    candidate = dep_mgmt.get((current_dep['groupId'], current_dep['artifactId']))
                    if candidate:
                        version = resolve(candidate)
                results.append({
                    'path': str(pom.relative_to(ROOT)),
                    'line': current_dep['line'],
                    'groupId': current_dep['groupId'],
                    'artifactId': current_dep['artifactId'],
                    'version': version or '',
                    'scope': current_dep.get('scope'),
                    'type': current_dep.get('type'),
                })
            current_dep = None
        if within_dependencies and '</dependencies>' in stripped:
            within_dependencies = False

# Print results
for dep in results:
    gav = f"{dep['groupId']}:{dep['artifactId']}:{dep['version']}" if dep['version'] else f"{dep['groupId']}:{dep['artifactId']}"
    print(f"{dep['path']}:{dep['line']} {gav}")
