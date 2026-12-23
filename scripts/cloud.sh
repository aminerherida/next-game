#!/bin/bash
# cloud.sh <command> : runs the command beside a pretend Firebase that has our true rules. Firebase wants Java 25, the rest of the build stays on 21.
export INSIDE="$*" JAVA21=$JAVA_HOME_21_X64; cd "$(dirname "$0")/../cloud"
JAVA_HOME=$JAVA_HOME_25_X64 PATH=$JAVA_HOME_25_X64/bin:$PATH npx --yes firebase-tools@16 emulators:exec --only auth,database --project demo-next 'cd .. && JAVA_HOME=$JAVA21 PATH=$JAVA21/bin:$PATH bash -c "$INSIDE"'
