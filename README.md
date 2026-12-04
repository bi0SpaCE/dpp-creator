# Batch- And Product-Level Digital Product Passport Creator

Library for the [Digital Twin (DT) repository](https://github.com/FraunhoferIOSB/FAAAST-Service) which is part of the [bi0SpaCE](https://bi0space.com) system.
It contains the `BatchSubmodelTemplateProcessor` which handles bi0SpaCE *Batch* DTs and creates *Digital Product Passports* (DPPs) from them.

Given a Batch DT, the processor exposes its operations (`CreateBatchDPP`, `CreateProductDPPs`) and, on invocation, instantiates the DPP template stored in the process submodel, fills in process and batch metadata specified using the [AAS Templating Language](https://github.com/bi0SpaCE/common-aas-templating-engine), stores the new DPP in a DPP repository, links the new DPP to the batch submodel, and returns a reference to the DPP endpoint:

```
Batch DT (AAS)
|
|-- [CreateBatchDPP(...)]
|-- [CreateProductDPPs(...)]
|
v
dpp-creator
|
|  instantiate DPP template
v
DPP(s)  --->  endpoints of the new DPPs
```

## Usage

> [!TIP]
> It is recommended to use this library as part of the [DT repository](https://github.com/bi0spaCE/dt-repository). The following setup only mirrors a similar setup as in the DT repository.

Requirements:
- JDK 21 (tested with JDK 21.0.12)
- Maven >= 3.9.9 (tested with maven 3.9.9)
- A GitHub personal access token (PAT, explained below)

The artifact is published to [GitHub Packages](https://github.com/bi0SpaCE/dpp-creator/pkgs/maven/dpp-creator) and depends on [common-fa3st-template-processing](https://github.com/bi0SpaCE/common-fa3st-template-processing), which is published to its own registry as well. Because Declare this in your `pom.xml`:

```xml
<repositories>
	<repository>
		<id>github</id>
		<url>https://maven.pkg.github.com/bi0SpaCE/*</url>
	</repository>
</repositories>
```

GitHub Packages requires authentication, even for public packages. Create a [personal access token](https://github.com/settings/tokens) with the `read:packages` scope and add the credentials to the `<servers>` section of your `~/.m2/settings.xml` (the server `id` must match the repository `id` above, so the same token is configured once per registry):

```xml
<servers>
	<server>
		<id>github</id>
		<username>YOUR_GITHUB_USERNAME</username>
		<password>YOUR_PERSONAL_ACCESS_TOKEN</password>
	</server>
</servers>
```

Then add the dependency to your project:

```xml
<dependency>
	<groupId>eu.bi0space</groupId>
	<artifactId>dpp-creator</artifactId>
	<version>0.5.0-SNAPSHOT</version>
</dependency>
```

Then register the processor in your FA³ST Service configuration:

```java
Service service = new Service(
		new ServiceConfig.Builder()
				.core(new CoreConfig.Builder().build())
				.persistence(new PersistenceInMemoryConfig())
				.fileStorage(new FileStorageInMemoryConfig())
				.endpoint(HttpEndpointConfig.builder()
						.hostname("http://localhost")
						.port(8080)
						.build())
				.messageBus(new MessageBusInternalConfig())
				.submodelTemplateProcessor(BatchTemplateProcessingConfig.builder()
						.dataCollectionConfig(DCOFConfig.builder()
								.restEndpoint("http://localhost:5002")
								.mqttEndpoint("tcp://localhost:1883")
								.build())
						.digitalTaggingConfig(DigitalTaggingConfig.builder()
								.endpoint("http://localhost:5003")
								.build())
						.materialFlowConfig(MFTConfig.builder()
								.endpoint("http://localhost:5001")
								.build())
						.scesConfig(SCESConfig.builder()
								.endpoint("http://localhost:5004")
								.build())
						.dppRepositoryConfig(new NoAuthDPPRepositoryConfig("http://localhost:5005"))
						.build())
				.build());
service.start();
```

The processor automatically detects submodels with the bi0SpaCE Batch semanticId when the AAS environment is loaded into the service.
Created DPPs are stored in the DPP repository if one is configured — via `NoAuthDPPRepositoryConfig`, `BasicAuthDPPRepositoryConfig` or `AuthHeaderDPPRepositoryConfig`, depending on how the repository is protected — and in the service's persistence otherwise.

### JSON config file

Alternatively, the processor can be declared in a FA³ST Service JSON config file:

```json
{
	"core": {
		"requestHandlerThreadPoolSize": 2
	},
	"endpoints": [
		{
			"@class": "de.fraunhofer.iosb.ilt.faaast.service.endpoint.http.HttpEndpoint",
			"hostname": "http://localhost",
			"port": 8080
		}
	],
	"persistence": {
		"@class": "de.fraunhofer.iosb.ilt.faaast.service.persistence.memory.PersistenceInMemory"
	},
	"fileStorage": {
		"@class": "de.fraunhofer.iosb.ilt.faaast.service.filestorage.memory.FileStorageInMemory"
	},
	"messageBus": {
		"@class": "de.fraunhofer.iosb.ilt.faaast.service.messagebus.internal.MessageBusInternal"
	},
	"submodelTemplateProcessors": [
		{
			"@class": "eu.bi0space.dpp.creator.BatchSubmodelTemplateProcessor",
			"dataCollectionConfig": {
				"restEndpoint": "http://localhost:5002",
				"mqttEndpoint": "tcp://localhost:1883"
			},
			"digitalTaggingConfig": {
				"endpoint": "http://localhost:5003"
			},
			"materialFlowConfig": {
				"endpoint": "http://localhost:5001"
			},
			"scesConfig": {
				"endpoint": "http://localhost:5004"
			}
		}
	]
}
```

Note that `@class` refers to the processor class (`BatchSubmodelTemplateProcessor`), from which FA³ST resolves the matching config class.
The DPP repository (`dppRepositoryConfig`) is currently only supported when configuring the service via the Java API, and defaults to the service's persistence.

Start the FA³ST Service Starter with the config file and your model:

```sh
java -jar starter-{version}.jar --config config.json --model model.aasx
```
