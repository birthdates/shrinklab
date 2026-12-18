.PHONY: run demo test build clean

PORT ?= 8080

run:
	scala-cli run . -- $(PORT)

demo:
	scala-cli run . -- --demo-cli

test:
	scala-cli test .

build:
	scala-cli compile .

clean:
	rm -rf .scala-build .bsp .bloop target
